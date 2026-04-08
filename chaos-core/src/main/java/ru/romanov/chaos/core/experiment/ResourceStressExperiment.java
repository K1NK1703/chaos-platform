package ru.romanov.chaos.core.experiment;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.V1Container;
import io.kubernetes.client.openapi.models.V1ObjectMeta;
import io.kubernetes.client.openapi.models.V1Pod;
import io.kubernetes.client.openapi.models.V1PodSpec;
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
 * Создаёт stress-под в namespace для нагрузки CPU и/или памяти.
 *
 * Использует образ polinux/stress (утилита `stress` из Linux).
 * Под создаётся с restartPolicy=Never и activeDeadlineSeconds,
 * чтобы автоматически завершиться после указанного времени.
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

    private final CoreV1Api coreV1Api;

    private static final String STRESS_IMAGE = "polinux/stress";

    @Override
    public ExperimentType getType() {
        return ExperimentType.RESOURCE_STRESS;
    }

    @Override
    public ExperimentResult execute(ExperimentParams params) {
        LocalDateTime startedAt = LocalDateTime.now();
        String namespace = params.getNamespace();
        String podName = "stress-" + UUID.randomUUID().toString().substring(0, 8);

        try {
            List<String> command = buildStressCommand(params);

            log.info("Creating stress pod [{}] in namespace [{}] with command: {}",
                    podName, namespace, command);

            // Создаём под с утилитой stress
            V1Pod stressPod = new V1Pod()
                    .metadata(new V1ObjectMeta()
                            .name(podName)
                            .namespace(namespace)
                            .labels(Map.of(
                                    "app", "chaos-stress",
                                    "chaos-experiment", "resource-stress"
                            )))
                    .spec(new V1PodSpec()
                            // Never — под не перезапускается после завершения
                            .restartPolicy("Never")
                            // Автоматическое завершение через N секунд (защита от зависания)
                            .activeDeadlineSeconds((long) params.getDurationSeconds() + 10)
                            .containers(List.of(
                                    new V1Container()
                                            .name("stress")
                                            .image(STRESS_IMAGE)
                                            .command(command)
                            )));

            coreV1Api.createNamespacedPod(namespace, stressPod).execute();

            log.info("Stress pod [{}] created, will run for {} seconds",
                    podName, params.getDurationSeconds());

            return ExperimentResult.builder()
                    .success(true)
                    .message("Stress pod created: " + podName
                            + ", duration: " + params.getDurationSeconds() + "s"
                            + ", cpu: " + params.getCpuLoad()
                            + ", memory: " + params.getMemoryLoad())
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();

        } catch (ApiException e) {
            log.error("Failed to create stress pod in namespace [{}]: {} (code={})",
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
     * Примеры:
     *   ["stress", "--cpu", "2", "--timeout", "60s"]
     *   ["stress", "--vm", "1", "--vm-bytes", "256M", "--timeout", "60s"]
     *   ["stress", "--cpu", "1", "--vm", "1", "--vm-bytes", "128M", "--timeout", "30s"]
     */
    private List<String> buildStressCommand(ExperimentParams params) {
        List<String> command = new ArrayList<>();
        command.add("stress");

        // CPU нагрузка: --cpu N (количество workers, каждый грузит 1 ядро)
        if (params.getCpuLoad() != null && !params.getCpuLoad().isBlank()) {
            command.add("--cpu");
            command.add(params.getCpuLoad());
        }

        // Memory нагрузка: --vm 1 --vm-bytes SIZE
        if (params.getMemoryLoad() != null && !params.getMemoryLoad().isBlank()) {
            command.add("--vm");
            command.add("1");
            command.add("--vm-bytes");
            command.add(params.getMemoryLoad());
        }

        // Тайм-аут — через сколько stress автоматически завершится
        command.add("--timeout");
        command.add(params.getDurationSeconds() + "s");

        return command;
    }
}
