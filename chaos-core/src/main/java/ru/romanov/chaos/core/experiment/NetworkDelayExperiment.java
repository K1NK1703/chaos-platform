package ru.romanov.chaos.core.experiment;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.apis.NetworkingV1Api;
import io.kubernetes.client.openapi.models.V1NetworkPolicy;
import io.kubernetes.client.openapi.models.V1NetworkPolicyIngressRule;
import io.kubernetes.client.openapi.models.V1NetworkPolicySpec;
import io.kubernetes.client.openapi.models.V1ObjectMeta;
import io.kubernetes.client.openapi.models.V1LabelSelector;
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
import java.util.Map;

/**
 * Блокирует сетевой трафик к подам через K8s NetworkPolicy.
 *
 * Логика:
 * 1. Определяем label целевого пода (app=xxx)
 * 2. Создаём NetworkPolicy с пустым ingress — блокирует ВСЕ входящие соединения
 * 3. Ждём durationSeconds
 * 4. Удаляем NetworkPolicy — трафик восстанавливается
 *
 * Это имитирует сетевой сбой: под жив, но недоступен для других сервисов.
 * Проверяем: есть ли таймауты, retry, circuit breaker в клиентах.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NetworkDelayExperiment implements ChaosExperiment {

    private final NetworkingV1Api networkingV1Api;
    private final CoreV1Api coreV1Api;

    private static final String POLICY_NAME_PREFIX = "chaos-network-deny-";

    @Override
    public ExperimentType getType() {
        return ExperimentType.NETWORK_DELAY;
    }

    @Override
    public ExperimentResult execute(ExperimentParams params) {
        LocalDateTime startedAt = LocalDateTime.now();
        String namespace = params.getNamespace();
        String policyName = POLICY_NAME_PREFIX + System.currentTimeMillis();

        try {
            // 1. Определяем label целевого пода
            String appLabel = resolveTargetLabel(namespace, params.getTargetPod());

            log.info("Creating NetworkPolicy [{}] in namespace [{}] for app={}, duration={}s",
                    policyName, namespace, appLabel, params.getDurationSeconds());

            // 2. Создаём NetworkPolicy: блокировка всего Ingress-трафика
            V1NetworkPolicy policy = new V1NetworkPolicy()
                    .metadata(new V1ObjectMeta()
                            .name(policyName)
                            .namespace(namespace)
                            .labels(Map.of("chaos-experiment", "network-delay")))
                    .spec(new V1NetworkPolicySpec()
                            .podSelector(new V1LabelSelector()
                                    .matchLabels(Map.of("app", appLabel)))
                            .policyTypes(List.of("Ingress"))
                            // Пустой ingress = deny all
                            .ingress(List.of()));

            networkingV1Api.createNamespacedNetworkPolicy(namespace, policy).execute();
            log.info("NetworkPolicy [{}] created — traffic blocked for app={}", policyName, appLabel);

            // 3. Ждём указанное время
            Thread.sleep(params.getDurationSeconds() * 1000L);

            // 4. Удаляем NetworkPolicy — трафик восстанавливается
            networkingV1Api.deleteNamespacedNetworkPolicy(policyName, namespace).execute();
            log.info("NetworkPolicy [{}] deleted — traffic restored", policyName);

            return ExperimentResult.builder()
                    .success(true)
                    .message("Network isolation applied to app=" + appLabel
                            + " for " + params.getDurationSeconds() + "s, then restored")
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cleanupPolicy(policyName, namespace);

            return ExperimentResult.builder()
                    .success(false)
                    .message("Experiment interrupted, policy cleaned up")
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();

        } catch (ApiException e) {
            log.error("Failed network experiment in namespace [{}]: {} (code={})",
                    namespace, e.getResponseBody(), e.getCode(), e);
            cleanupPolicy(policyName, namespace);

            return ExperimentResult.builder()
                    .success(false)
                    .message("K8s API error: " + e.getResponseBody())
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Определяет label "app" целевого пода.
     * Если targetPod указан — ищем конкретный под и берём его label.
     * Если нет — берём первый Running-под в namespace.
     */
    private String resolveTargetLabel(String namespace, String targetPod) throws ApiException {
        V1PodList podList = coreV1Api.listNamespacedPod(namespace).execute();

        V1Pod pod;
        if (targetPod != null && !targetPod.isBlank()) {
            pod = podList.getItems().stream()
                    .filter(p -> p.getMetadata() != null
                            && targetPod.equals(p.getMetadata().getName()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Pod not found: " + targetPod));
        } else {
            pod = podList.getItems().stream()
                    .filter(p -> p.getStatus() != null
                            && "Running".equals(p.getStatus().getPhase()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "No running pods in namespace: " + namespace));
        }

        if (pod.getMetadata() == null || pod.getMetadata().getLabels() == null) {
            throw new IllegalStateException("Pod has no labels");
        }

        String appLabel = pod.getMetadata().getLabels().get("app");
        if (appLabel == null) {
            throw new IllegalStateException("Pod has no 'app' label");
        }

        return appLabel;
    }

    private void cleanupPolicy(String policyName, String namespace) {
        try {
            networkingV1Api.deleteNamespacedNetworkPolicy(policyName, namespace).execute();
            log.info("Cleaned up NetworkPolicy [{}]", policyName);
        } catch (ApiException e) {
            log.warn("Failed to cleanup NetworkPolicy [{}]: {}", policyName, e.getMessage());
        }
    }
}
