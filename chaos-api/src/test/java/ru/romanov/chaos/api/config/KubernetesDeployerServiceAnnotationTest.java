package ru.romanov.chaos.api.config;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class KubernetesDeployerServiceAnnotationTest {

    private final KubernetesDeployer deployer = new KubernetesDeployer(null, null, null);

    @Test
    void probeTarget_withMetrics_getsAllAnnotations() {
        UUID id = UUID.randomUUID();
        Map<String, String> a = deployer.buildServiceAnnotations(
                id, true, 8081, "/actuator/health", 8081, "/actuator/prometheus");

        assertThat(a).containsEntry("prometheus.io/deployment-id", id.toString());
        assertThat(a).containsEntry("prometheus.io/probe", "true");
        assertThat(a).containsEntry("prometheus.io/probe-path", "/actuator/health");
        assertThat(a).containsEntry("prometheus.io/probe-port", "8081");
        assertThat(a).containsEntry("prometheus.io/scrape", "true");
        assertThat(a).containsEntry("prometheus.io/metrics-path", "/actuator/prometheus");
    }

    @Test
    void nonProbeTarget_onlyGetsDeploymentId() {
        UUID id = UUID.randomUUID();
        Map<String, String> a = deployer.buildServiceAnnotations(
                id, false, 5432, null, null, null);

        assertThat(a).containsOnlyKeys("prometheus.io/deployment-id");
    }

    @Test
    void probeTarget_withoutMetrics_hasNoScrapeAnnotations() {
        UUID id = UUID.randomUUID();
        Map<String, String> a = deployer.buildServiceAnnotations(
                id, true, 8081, "/actuator/health", 8081, null);

        assertThat(a).containsKey("prometheus.io/probe");
        assertThat(a).doesNotContainKey("prometheus.io/scrape");
        assertThat(a).doesNotContainKey("prometheus.io/metrics-path");
    }
}
