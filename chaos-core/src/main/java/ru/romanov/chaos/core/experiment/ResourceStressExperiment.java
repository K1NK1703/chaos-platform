package ru.romanov.chaos.core.experiment;

import io.kubernetes.client.custom.V1Patch;
import io.kubernetes.client.openapi.ApiClient;
import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.V1Pod;
import io.kubernetes.client.openapi.models.V1PodList;
import io.kubernetes.client.util.PatchUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.core.model.ExperimentResult;
import ru.romanov.chaos.db.enums.ExperimentType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class ResourceStressExperiment implements ChaosExperiment {

    private final CoreV1Api coreV1Api;
    private final ApiClient apiClient;

    private static final String STRESS_IMAGE = "polinux/stress";
    private static final String SERVICE_APP_LABEL_EXCLUDE = "chaos-stress";

    @Override
    public ExperimentType getType() {
        return ExperimentType.RESOURCE_STRESS;
    }

    @Override
    public ExperimentResult execute(ExperimentParams params) {
        LocalDateTime startedAt = LocalDateTime.now();
        String namespace = params.getNamespace();
        String containerName = "stress-" + UUID.randomUUID().toString().substring(0, 8);

        try {
            String podName = resolveTargetPod(namespace, params.getTargetPod());
            String command = buildStressCommandJson(params);

            String patch = """
                    {"spec":{"ephemeralContainers":[{"name":"%s","image":"%s","command":%s}]}}
                    """.formatted(containerName, STRESS_IMAGE, command);

            log.info("Injecting ephemeral stress container [{}] into pod [{}] in ns [{}]: {}",
                    containerName, podName, namespace, patch);

            PatchUtils.patch(
                    V1Pod.class,
                    () -> coreV1Api.patchNamespacedPodEphemeralcontainers(
                            podName, namespace, new V1Patch(patch)).buildCall(null),
                    V1Patch.PATCH_FORMAT_STRATEGIC_MERGE_PATCH,
                    apiClient);

            log.info("Stress container [{}] injected, observing for {}s",
                    containerName, params.getDurationSeconds());

            Thread.sleep(params.getDurationSeconds() * 1000L);

            return ExperimentResult.builder()
                    .success(true)
                    .message("Stress injected into pod " + podName
                            + " (container " + containerName + "), duration "
                            + params.getDurationSeconds() + "s, cpu " + params.getCpuLoad()
                            + ", memory " + params.getMemoryLoad())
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
            log.error("Failed to inject stress in namespace [{}]: {} (code={})",
                    namespace, e.getResponseBody(), e.getCode(), e);
            return ExperimentResult.builder()
                    .success(false)
                    .message("K8s API error: " + e.getResponseBody())
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build();
        }
    }

    private String resolveTargetPod(String namespace, String targetPod) throws ApiException {
        V1PodList podList = coreV1Api.listNamespacedPod(namespace).execute();

        if (targetPod != null && !targetPod.isBlank()) {
            return podList.getItems().stream()
                    .filter(p -> p.getMetadata() != null && targetPod.equals(p.getMetadata().getName()))
                    .map(p -> p.getMetadata().getName())
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Pod not found: " + targetPod));
        }

        return podList.getItems().stream()
                .filter(p -> p.getStatus() != null && "Running".equals(p.getStatus().getPhase()))
                .filter(p -> p.getMetadata() != null
                        && p.getMetadata().getLabels() != null
                        && !SERVICE_APP_LABEL_EXCLUDE.equals(p.getMetadata().getLabels().get("app")))
                .map(p -> p.getMetadata().getName())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No running application pods in namespace: " + namespace));
    }

    String buildStressCommandJson(ExperimentParams params) {
        List<String> cmd = new ArrayList<>();
        cmd.add("stress");
        if (params.getCpuLoad() != null && !params.getCpuLoad().isBlank()) {
            cmd.add("--cpu");
            cmd.add(params.getCpuLoad());
        }
        if (params.getMemoryLoad() != null && !params.getMemoryLoad().isBlank()) {
            cmd.add("--vm");
            cmd.add("1");
            cmd.add("--vm-bytes");
            cmd.add(params.getMemoryLoad());
        }
        cmd.add("--timeout");
        cmd.add(params.getDurationSeconds() + "s");
        return cmd.stream()
                .map(s -> "\"" + s + "\"")
                .collect(Collectors.joining(",", "[", "]"));
    }
}
