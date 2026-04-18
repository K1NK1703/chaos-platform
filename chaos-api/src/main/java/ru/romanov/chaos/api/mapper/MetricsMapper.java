package ru.romanov.chaos.api.mapper;

import org.springframework.stereotype.Component;
import ru.romanov.chaos.metrics.service.MetricsQueryService.ExperimentMetricsAggregate;
import ru.romanov.chaos.spec.model.ExperimentMetricsItem;

@Component
public class MetricsMapper {

    public ExperimentMetricsItem toItem(ExperimentMetricsAggregate aggregate) {
        ExperimentMetricsItem item = new ExperimentMetricsItem();
        item.setExperimentId(aggregate.experimentId());
        item.setExperimentType(aggregate.experimentType() == null ? null : aggregate.experimentType().name());
        item.setStartedAt(aggregate.startedAt());
        item.setFinishedAt(aggregate.finishedAt());
        item.setUptime(aggregate.uptime());
        item.setMttrSeconds(aggregate.mttrSeconds());
        item.setMtbfSeconds(aggregate.mtbfSeconds());
        item.setErrorRate(aggregate.errorRate());
        return item;
    }
}