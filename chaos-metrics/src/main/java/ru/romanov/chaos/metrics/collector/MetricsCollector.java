package ru.romanov.chaos.metrics.collector;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.romanov.chaos.core.event.ExperimentCompletedEvent;
import ru.romanov.chaos.db.entity.DeploymentRecord;
import ru.romanov.chaos.db.entity.ExperimentMetricRecord;
import ru.romanov.chaos.db.entity.ExperimentRecord;
import ru.romanov.chaos.db.repository.DeploymentRepository;
import ru.romanov.chaos.db.repository.ExperimentMetricRepository;
import ru.romanov.chaos.db.repository.ExperimentRepository;
import ru.romanov.chaos.metrics.calculator.ResilienceCalculator;
import ru.romanov.chaos.metrics.calculator.ResilienceMetrics;
import ru.romanov.chaos.metrics.client.PrometheusClient;
import ru.romanov.chaos.metrics.client.PrometheusSample;
import ru.romanov.chaos.metrics.config.PrometheusProperties;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class MetricsCollector {

    public static final String METRIC_UPTIME = "uptime";
    public static final String METRIC_MTTR = "mttr";
    public static final String METRIC_MTBF = "mtbf";
    public static final String METRIC_ERROR_RATE = "error_rate";

    private final PrometheusClient prometheusClient;
    private final ResilienceCalculator calculator;
    private final ExperimentRepository experimentRepository;
    private final ExperimentMetricRepository metricRepository;
    private final DeploymentRepository deploymentRepository;
    private final PrometheusProperties properties;

    public void collect(ExperimentCompletedEvent event) {
        if (event.startedAt() == null || event.finishedAt() == null) {
            log.warn("Experiment [{}] has null timestamps — skipping metrics collection", event.experimentId());
            return;
        }
        
        long waitMs = (long) (properties.windowPaddingSeconds() + properties.stepSeconds()) * 1000L;
        try {
            Thread.sleep(waitMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Metrics collection interrupted for experiment [{}]", event.experimentId());
            return;
        }

        ExperimentRecord experiment = experimentRepository.findById(event.experimentId()).orElse(null);
        if (experiment == null) {
            log.warn("Experiment [{}] not found — skipping metrics collection", event.experimentId());
            return;
        }

        DeploymentRecord deployment = deploymentRepository.findById(event.deploymentId()).orElse(null);
        if (deployment == null) {
            log.warn("Deployment [{}] not found — skipping metrics collection", event.deploymentId());
            return;
        }

        int padding = properties.windowPaddingSeconds();
        Instant windowStart = toInstant(event.startedAt()).minusSeconds(padding);
        Instant windowEnd = toInstant(event.finishedAt()).plusSeconds(padding);
        String deploymentId = deployment.getId().toString();

        List<PrometheusSample> probeSeries = prometheusClient.queryRange(
                buildProbeQuery(deploymentId),
                windowStart, windowEnd, properties.stepSeconds()
        );

        ResilienceMetrics metrics = calculator.calculate(probeSeries);

        List<ExperimentMetricRecord> records = new ArrayList<>();
        records.add(buildMetric(experiment, METRIC_UPTIME, metrics.uptime()));
        records.add(buildMetric(experiment, METRIC_MTTR, metrics.mttrSeconds()));
        records.add(buildMetric(experiment, METRIC_MTBF, metrics.mtbfSeconds()));

        if (deployment.getMetricsPath() != null && !deployment.getMetricsPath().isBlank()) {
            Double errorRate = prometheusClient.queryScalar(
                    buildErrorRateQuery(deploymentId, windowStart, windowEnd),
                    windowEnd
            );
            if (errorRate != null) {
                records.add(buildMetric(experiment, METRIC_ERROR_RATE, errorRate));
            }
        }

        metricRepository.saveAll(records);

        log.info("Metrics for experiment [{}] saved: uptime={}, mttr={}s, mtbf={}s",
                event.experimentId(), metrics.uptime(), metrics.mttrSeconds(), metrics.mtbfSeconds());
    }

    private String buildProbeQuery(String deploymentId) {
        return "probe_success{deployment_id=\"" + deploymentId + "\"}";
    }

    private String buildErrorRateQuery(String deploymentId, Instant start, Instant end) {
        long rangeSec = Math.max(end.getEpochSecond() - start.getEpochSecond(), 30);
        String range = rangeSec + "s";
        return "sum(increase(http_server_requests_seconds_count{deployment_id=\"" + deploymentId + "\",status=~\"5..\"}[" + range + "])) "
                + "/ sum(increase(http_server_requests_seconds_count{deployment_id=\"" + deploymentId + "\"}[" + range + "]))";
    }

    private ExperimentMetricRecord buildMetric(ExperimentRecord experiment, String name, double value) {
        ExperimentMetricRecord record = new ExperimentMetricRecord();
        record.setExperiment(experiment);
        record.setMetricName(name);
        record.setMetricValue(value);
        record.setRecordedAt(LocalDateTime.now());
        return record;
    }

    private Instant toInstant(LocalDateTime time) {
        return time.atZone(ZoneId.systemDefault()).toInstant();
    }
}
