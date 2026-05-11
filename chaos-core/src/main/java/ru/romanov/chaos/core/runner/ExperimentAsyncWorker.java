package ru.romanov.chaos.core.runner;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import ru.romanov.chaos.core.event.ExperimentCompletedEvent;
import ru.romanov.chaos.core.experiment.ChaosExperiment;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.core.model.ExperimentResult;
import ru.romanov.chaos.db.entity.ExperimentRecord;
import ru.romanov.chaos.db.enums.ExperimentStatus;
import ru.romanov.chaos.db.enums.ExperimentType;
import ru.romanov.chaos.db.repository.ExperimentRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Воркер, выполняющий эксперимент в отдельном потоке.
 *
 * Выделен в отдельный бин специально для @Async — самовызов внутри ExperimentRunner
 * обходит Spring proxy и выполняется синхронно, блокируя HTTP-поток. Cross-bean вызов
 * (ExperimentRunner → ExperimentAsyncWorker) проходит через прокси, и @Async реально
 * выполняется в пуле experimentExecutor.
 */
@Component
@Slf4j
public class ExperimentAsyncWorker {

    private final ExperimentRepository experimentRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Map<ExperimentType, ChaosExperiment> experiments;

    public ExperimentAsyncWorker(ExperimentRepository experimentRepository,
                                 ApplicationEventPublisher eventPublisher,
                                 List<ChaosExperiment> experimentList) {
        this.experimentRepository = experimentRepository;
        this.eventPublisher = eventPublisher;
        this.experiments = experimentList.stream()
                .collect(Collectors.toMap(ChaosExperiment::getType, Function.identity()));
    }

    @Async("experimentExecutor")
    public void runExperiment(UUID experimentId, ExperimentType type, ExperimentParams params) {
        log.info("Starting experiment [{}] of type [{}]", experimentId, type);

        ExperimentRecord record = experimentRepository.findById(experimentId).orElseThrow();
        record.setStatus(ExperimentStatus.RUNNING);
        record.setStartedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        experimentRepository.save(record);

        ChaosExperiment experiment = experiments.get(type);
        if (experiment == null) {
            failExperiment(record, "No implementation found for type: " + type);
            return;
        }

        try {
            ExperimentResult result = experiment.execute(params);

            record.setFinishedAt(result.getFinishedAt());
            record.setResult(result.getMessage());
            record.setStatus(result.isSuccess()
                    ? ExperimentStatus.COMPLETED
                    : ExperimentStatus.FAILED);
            record.setUpdatedAt(LocalDateTime.now());
            experimentRepository.save(record);

            log.info("Experiment [{}] finished: status={}, message={}",
                    experimentId, record.getStatus(), result.getMessage());

            publishCompleted(record);

        } catch (Exception e) {
            log.error("Experiment [{}] threw exception", experimentId, e);
            failExperiment(record, "Unexpected error: " + e.getMessage());
        }
    }

    private void failExperiment(ExperimentRecord record, String message) {
        record.setStatus(ExperimentStatus.FAILED);
        record.setResult(message);
        record.setFinishedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        experimentRepository.save(record);
        publishCompleted(record);
    }

    private void publishCompleted(ExperimentRecord record) {
        eventPublisher.publishEvent(new ExperimentCompletedEvent(
                record.getId(),
                record.getDeployment().getId(),
                record.getType(),
                record.getStatus(),
                record.getStartedAt(),
                record.getFinishedAt()
        ));
    }
}
