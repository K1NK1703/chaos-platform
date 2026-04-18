package ru.romanov.chaos.metrics.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.romanov.chaos.core.event.ExperimentCompletedEvent;
import ru.romanov.chaos.metrics.collector.MetricsCollector;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExperimentCompletedListener {

    private final MetricsCollector metricsCollector;

    @Async("experimentExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onExperimentCompleted(ExperimentCompletedEvent event) {
        try {
            metricsCollector.collect(event);
        } catch (Exception e) {
            log.error("Failed to collect metrics for experiment [{}]", event.experimentId(), e);
        }
    }
}
