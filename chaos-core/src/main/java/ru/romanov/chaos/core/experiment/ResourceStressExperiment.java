package ru.romanov.chaos.core.experiment;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.BatchV1Api;
import io.kubernetes.client.openapi.models.V1Container;
import io.kubernetes.client.openapi.models.V1Job;
import io.kubernetes.client.openapi.models.V1JobSpec;
import io.kubernetes.client.openapi.models.V1ObjectMeta;
import io.kubernetes.client.openapi.models.V1PodSpec;
import io.kubernetes.client.openapi.models.V1PodTemplateSpec;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.romanov.chaos.db.enums.ExperimentType;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.core.model.ExperimentResult;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Создаёт stress-Job в namespace для нагрузки CPU и/или памяти.
 *
 * Использует образ polinux/stress (утилита `stress` из Linux).
 * Job создаётся с backoffLimit=0 (без ретраев) и activeDeadlineSeconds
 * для автоматического завершения. После создания Job эксперимент СПИТ
 * durationSeconds — это окно наблюдения для метрик (без него finishedAt
 * был бы равен моменту отправки команды и окно для MetricsCollector
 * выродилось бы в 0 секунд).
 *
 * Примеры нагрузки:
 * - CPU: stress --cpu 2 --timeout 60s  (2 ядра на 60 секунд)
 * - Memory: stress --vm 1 --vm-bytes 256M --timeout 60s  (256 МБ на 60 секунд)
 *
 * Это имитирует "noisy neighbor" — ситуацию, когда соседний
 * контейнер забирает все ресурсы ноды.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ResourceStressExperiment implements ChaosExperiment {

    private final BatchV1Api batchV1Api;

    private static final String STRESS_IMAGE = "polinux/stress";

    @Override
    public ExperimentType getType() {
        return ExperimentType.RESOURCE_STRESS;
    }

    @Override
    public ExperimentResult execute(ExperimentParams params) {
        LocalDateTime startedAt = LocalDateTime.now();
        String namespace = params.getNamespace();
        String jobName = "stress-" + UUID.randomUUID().toString().substring(0, 8);

        try {
            List<String> command = buildStressCommand(params);

            log.info("Creating stress job [{}] in namespace [{}] with command: {}",
                    jobName, namespace, command);

            V1Job stressJob = new V1Job()
                    .metadata(new V1ObjectMeta()
                            .name(jobName)
                            .namespace(namespace)
                            .labels(Map.of(
                                    "app", "chaos-stress",
                                    "chaos-experiment", "resource-stress"
                            )))
                    .spec(new V1JobSpec()
                            // Не ретраить при падении
                            .backoffLimit(0)
                            // Автоматическое завершение через N секунд
                            .activeDeadlineSeconds((long) params.getDurationSeconds() + 10)
                            // Удалить поды Job через 60 секунд после завершения
                            .ttlSecondsAfterFinished(60)
                            .template(new V1PodTemplateSpec()
                                    .metadata(new V1ObjectMeta()
                                            .labels(Map.of(
                                                    "app", "chaos-stress",
                                                    "chaos-experiment", "resource-stress"
                                            )))
                                    .spec(new V1PodSpec()
                                            .restartPolicy("Never")
                                            .containers(List.of(
                                                    new V1Container()
                                                            .name("stress")
                                                            .image(STRESS_IMAGE)
                                                            .command(command)
                                            )))));

            batchV1Api.createNamespacedJob(namespace, stressJob).execute();

            log.info("Stress job [{}] created, observing for {} seconds",
                    jobName, params.getDurationSeconds());

            // Окно наблюдения: stress-Job отрабатывает durationSeconds (плюс activeDeadlineSeconds
            // на запас). Ждём столько же, чтобы finishedAt совпал с концом нагрузки и метрики
            // считались на правильном окне.
            Thread.sleep(params.getDurationSeconds() * 1000L);

            return ExperimentResult.builder()
                    .success(true)
                    .message("Stress job: " + jobName
                            + ", duration: " + params.getDurationSeconds() + "s"
                            + ", cpu: " + params.getCpuLoad()
                            + ", memory: " + params.getMemoryLoad())
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ExperimentResult.builder()
                    .success(false)
                    .message("Experiment interrupted during observation window")
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();

        } catch (ApiException e) {
            log.error("Failed to create stress job in namespace [{}]: {} (code={})",
                    namespace, e.getResponseBody(), e.getCode(), e);

            return ExperimentResult.builder()
                    .success(false)
                    .message("K8s API error: " + e.getResponseBody())
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Собирает команду для утилиты stress.
     */
    private List<String> buildStressCommand(ExperimentParams params) {
        List<String> command = new ArrayList<>();
        command.add("stress");

        if (params.getCpuLoad() != null && !params.getCpuLoad().isBlank()) {
            command.add("--cpu");
            command.add(params.getCpuLoad());
        }

        if (params.getMemoryLoad() != null && !params.getMemoryLoad().isBlank()) {
            command.add("--vm");
            command.add("1");
            command.add("--vm-bytes");
            command.add(params.getMemoryLoad());
        }

        command.add("--timeout");
        command.add(params.getDurationSeconds() + "s");

        return command;
    }
}