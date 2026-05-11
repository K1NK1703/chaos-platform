package ru.romanov.chaos.core.experiment;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.V1Pod;
import io.kubernetes.client.openapi.models.V1PodList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.romanov.chaos.db.enums.ExperimentType;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.core.model.ExperimentResult;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Убивает под в заданном namespace.
 *
 * Логика:
 * 1. Получаем список Running-подов в namespace
 * 2. Если указан targetPod — удаляем его, иначе выбираем случайный
 * 3. Удаляем под через K8s API (gracePeriodSeconds = 0 — немедленно)
 * 4. Kubernetes сам поднимет новый под через ReplicaSet
 * 5. Ждём durationSeconds — окно наблюдения для замера MTTR (под падает,
 *    новый поднимается, проходит readiness; вне этого окна метрики не имеют смысла)
 *
 * Это базовый тест отказоустойчивости: если приложение правильно
 * сконфигурировано (replicas > 1, readiness probe), то пользователи
 * не заметят потери одного пода.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PodKillExperiment implements ChaosExperiment {

    private final CoreV1Api coreV1Api;

    @Override
    public ExperimentType getType() {
        return ExperimentType.POD_KILL;
    }

    @Override
    public ExperimentResult execute(ExperimentParams params) {
        LocalDateTime startedAt = LocalDateTime.now();
        String namespace = params.getNamespace();

        try {
            // 1. Получаем все Running-поды в namespace
            V1PodList podList = coreV1Api.listNamespacedPod(namespace)
                    .execute();

            List<V1Pod> runningPods = podList.getItems().stream()
                    .filter(pod -> pod.getStatus() != null
                            && "Running".equals(pod.getStatus().getPhase()))
                    .toList();

            if (runningPods.isEmpty()) {
                return ExperimentResult.builder()
                        .success(false)
                        .message("No running pods found in namespace: " + namespace)
                        .startedAt(startedAt)
                        .finishedAt(LocalDateTime.now())
                        .build();
            }

            // 2. Выбираем под: конкретный или случайный
            V1Pod targetPod = selectPod(runningPods, params.getTargetPod());
            String podName = extractPodName(targetPod);

            log.info("Killing pod [{}] in namespace [{}]", podName, namespace);

            // 3. Удаляем под (gracePeriod=0 для немедленного удаления)
            coreV1Api.deleteNamespacedPod(podName, namespace)
                    .gracePeriodSeconds(0)
                    .execute();

            log.info("Pod [{}] killed successfully, observing for {}s", podName, params.getDurationSeconds());

            // Окно наблюдения: ждём, пока ReplicaSet поднимет новый под и тот пройдёт readiness.
            // В этом окне MetricsCollector замеряет dip uptime и MTTR.
            Thread.sleep(params.getDurationSeconds() * 1000L);

            return ExperimentResult.builder()
                    .success(true)
                    .message("Pod killed: " + podName + ", observed for " + params.getDurationSeconds() + "s")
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
            log.error("Failed to kill pod in namespace [{}]: {} (code={})",
                    namespace, e.getResponseBody(), e.getCode(), e);

            return ExperimentResult.builder()
                    .success(false)
                    .message("K8s API error: " + e.getResponseBody())
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();
        }
    }

    private String extractPodName(V1Pod pod) {
        if (pod.getMetadata() == null || pod.getMetadata().getName() == null) {
            throw new IllegalStateException("Pod has no metadata or name");
        }
        return pod.getMetadata().getName();
    }

    private V1Pod selectPod(List<V1Pod> pods, String targetPodName) {
        if (targetPodName != null && !targetPodName.isBlank()) {
            return pods.stream()
                    .filter(p -> p.getMetadata() != null
                            && targetPodName.equals(p.getMetadata().getName()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Pod not found: " + targetPodName));
        }
        // Случайный выбор — имитация реального хаоса
        int index = ThreadLocalRandom.current().nextInt(pods.size());
        return pods.get(index);
    }
}
