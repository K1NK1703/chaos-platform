package ru.romanov.chaos.core.runner;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.db.entity.DeploymentRecord;
import ru.romanov.chaos.db.entity.ExperimentRecord;
import ru.romanov.chaos.db.enums.ExperimentStatus;
import ru.romanov.chaos.db.enums.ExperimentType;
import ru.romanov.chaos.db.repository.DeploymentRepository;
import ru.romanov.chaos.db.repository.ExperimentRepository;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Оркестратор хаос-экспериментов.
 *
 * Жизненный цикл эксперимента:
 * 1. submit() — создаёт запись в БД (PENDING), коммитит транзакцию, делегирует
 *    выполнение в {@link ExperimentAsyncWorker} (cross-bean вызов через proxy → @Async).
 * 2. ExperimentAsyncWorker.runExperiment() — отдельный поток:
 *    - Меняет статус на RUNNING
 *    - Находит реализацию ChaosExperiment по типу (Strategy)
 *    - Вызывает execute()
 *    - Записывает результат, меняет статус на COMPLETED/FAILED
 *    - Публикует ExperimentCompletedEvent
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ExperimentRunner {

    private final ExperimentRepository experimentRepository;
    private final DeploymentRepository deploymentRepository;
    private final ExperimentAsyncWorker asyncWorker;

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

        params.setDeploymentId(deploymentId);
        params.setNamespace(deployment.getNamespaceName());

        log.info("Experiment [{}] submitted: type={}, deployment={}, namespace={}",
                experimentId, type, deploymentId, deployment.getNamespaceName());

        // Запускаем воркер ТОЛЬКО после коммита текущей транзакции — иначе воркер
        // в своём потоке/транзакции может не увидеть только что вставленную запись.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                asyncWorker.runExperiment(experimentId, type, params);
            }
        });

        return experimentId;
    }
}
