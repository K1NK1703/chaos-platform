package ru.romanov.chaos.core.runner;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.romanov.chaos.core.event.ExperimentCompletedEvent;
import ru.romanov.chaos.db.entity.DeploymentRecord;
import ru.romanov.chaos.db.entity.ExperimentRecord;
import ru.romanov.chaos.db.enums.ExperimentStatus;
import ru.romanov.chaos.db.enums.ExperimentType;
import ru.romanov.chaos.db.repository.DeploymentRepository;
import ru.romanov.chaos.core.experiment.ChaosExperiment;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.core.model.ExperimentResult;
import ru.romanov.chaos.db.repository.ExperimentRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Оркестратор хаос-экспериментов.
 *
 * Жизненный цикл эксперимента:
 * 1. submit() — создаёт запись в БД (PENDING), возвращает ID
 * 2. runExperiment() — @Async, выполняется в отдельном потоке:
 *    - Меняет статус на RUNNING
 *    - Находит реализацию ChaosExperiment по типу (Strategy)
 *    - Вызывает execute()
 *    - Записывает результат, меняет статус на COMPLETED/FAILED
 *
 * Все реализации ChaosExperiment инжектятся через Spring (List<ChaosExperiment>)
 * и индексируются по ExperimentType в Map — это паттерн Strategy + Registry.
 */
@Service
@Slf4j
public class ExperimentRunner {

    private final ExperimentRepository experimentRepository;
    private final DeploymentRepository deploymentRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Map<ExperimentType, ChaosExperiment> experiments;

    public ExperimentRunner(ExperimentRepository experimentRepository,
                            DeploymentRepository deploymentRepository,
                            ApplicationEventPublisher eventPublisher,
                            List<ChaosExperiment> experimentList) {
        this.experimentRepository = experimentRepository;
        this.deploymentRepository = deploymentRepository;
        this.eventPublisher = eventPublisher;
        this.experiments = experimentList.stream()
                .collect(Collectors.toMap(ChaosExperiment::getType, Function.identity()));
    }

    /**
     * Создаёт эксперимент в БД и запускает его асинхронно.
     * Возвращает ID эксперимента для отслеживания.
     */
    @Transactional
    public UUID submit(UUID deploymentId, ExperimentType type, ExperimentParams params) {
        DeploymentRecord deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Deployment not found: " + deploymentId));

        LocalDateTime now = LocalDateTime.now();

        ExperimentRecord record = new ExperimentRecord();
        record.setDeployment(deployment);
        record.setType(type);
        record.setStatus(ExperimentStatus.PENDING);
        record.setCreatedAt(now);
        record.setUpdatedAt(now);

        record = experimentRepository.save(record);
        UUID experimentId = record.getId();

        // Заполняем namespace из деплоймента
        params.setDeploymentId(deploymentId);
        params.setNamespace(deployment.getNamespaceName());

        log.info("Experiment [{}] submitted: type={}, deployment={}, namespace={}",
                experimentId, type, deploymentId, deployment.getNamespaceName());

        // Запускаем в отдельном потоке
        runExperiment(experimentId, type, params);

        return experimentId;
    }

    /**
     * Асинхронно выполняет эксперимент.
     * Работает в отдельном потоке из пула experimentExecutor,
     * чтобы не блокировать HTTP-запрос.
     */
    @Async("experimentExecutor")
    public void runExperiment(UUID experimentId, ExperimentType type, ExperimentParams params) {
        log.info("Starting experiment [{}] of type [{}]", experimentId, type);

        // Обновляем статус на RUNNING
        ExperimentRecord record = experimentRepository.findById(experimentId).orElseThrow();
        record.setStatus(ExperimentStatus.RUNNING);
        record.setStartedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        experimentRepository.save(record);

        // Находим реализацию по типу
        ChaosExperiment experiment = experiments.get(type);
        if (experiment == null) {
            failExperiment(record, "No implementation found for type: " + type);
            return;
        }

        try {
            // Выполняем эксперимент
            ExperimentResult result = experiment.execute(params);

            // Записываем результат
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
