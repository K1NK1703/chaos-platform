package ru.romanov.chaos.metrics.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.romanov.chaos.db.entity.ExperimentMetricRecord;
import ru.romanov.chaos.db.entity.ExperimentRecord;
import ru.romanov.chaos.db.enums.ExperimentType;
import ru.romanov.chaos.db.repository.ExperimentMetricRepository;
import ru.romanov.chaos.metrics.collector.MetricsCollector;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MetricsQueryService {

    private final ExperimentMetricRepository metricRepository;

    /**
     * Возвращает метрики всех экспериментов по deploymentId, сгруппированные по эксперименту.
     * Каждая строка experiment_metrics — это одна пара (name, value). На один эксперимент —
     * 3..4 строки (uptime, mttr, mtbf, optional error_rate).
     */
    @Transactional(readOnly = true)
    public List<ExperimentMetricsAggregate> findByDeploymentId(UUID deploymentId) {
        List<ExperimentMetricRecord> rows =
                metricRepository.findByExperimentDeploymentIdOrderByRecordedAtDesc(deploymentId);

        Map<UUID, ExperimentMetricsAggregate> byExperiment = new LinkedHashMap<>();
        for (ExperimentMetricRecord row : rows) {
            ExperimentRecord experiment = row.getExperiment();
            ExperimentMetricsAggregate aggregate = byExperiment.computeIfAbsent(
                    experiment.getId(),
                    id -> new ExperimentMetricsAggregate(
                            experiment.getId(),
                            experiment.getType(),
                            experiment.getStartedAt(),
                            experiment.getFinishedAt()
                    )
            );
            aggregate.put(row.getMetricName(), row.getMetricValue());
        }
        return new ArrayList<>(byExperiment.values());
    }

    public static final class ExperimentMetricsAggregate {
        private final UUID experimentId;
        private final ExperimentType experimentType;
        private final LocalDateTime startedAt;
        private final LocalDateTime finishedAt;
        private final Map<String, Double> metrics = new LinkedHashMap<>();

        ExperimentMetricsAggregate(UUID experimentId,
                                   ExperimentType experimentType,
                                   LocalDateTime startedAt,
                                   LocalDateTime finishedAt) {
            this.experimentId = experimentId;
            this.experimentType = experimentType;
            this.startedAt = startedAt;
            this.finishedAt = finishedAt;
        }

        void put(String name, Double value) {
            metrics.put(name, value);
        }

        public UUID experimentId() {
            return experimentId;
        }

        public ExperimentType experimentType() {
            return experimentType;
        }

        public LocalDateTime startedAt() {
            return startedAt;
        }

        public LocalDateTime finishedAt() {
            return finishedAt;
        }

        public Double uptime() {
            return metrics.get(MetricsCollector.METRIC_UPTIME);
        }

        public Double mttrSeconds() {
            return metrics.get(MetricsCollector.METRIC_MTTR);
        }

        public Double mtbfSeconds() {
            return metrics.get(MetricsCollector.METRIC_MTBF);
        }

        public Double errorRate() {
            return metrics.get(MetricsCollector.METRIC_ERROR_RATE);
        }
    }
}
