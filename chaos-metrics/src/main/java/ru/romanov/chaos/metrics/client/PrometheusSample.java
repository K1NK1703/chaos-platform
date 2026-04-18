package ru.romanov.chaos.metrics.client;

public record PrometheusSample(double timestampSeconds, double value) {
}
