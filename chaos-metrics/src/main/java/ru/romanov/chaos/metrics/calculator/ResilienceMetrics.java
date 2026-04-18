package ru.romanov.chaos.metrics.calculator;

public record ResilienceMetrics(
        double uptime,
        double mttrSeconds,
        double mtbfSeconds
) {}
