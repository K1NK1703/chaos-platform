package ru.romanov.chaos.metrics.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "chaos.metrics.prometheus")
public record PrometheusProperties(
        String url,
        Integer windowPaddingSeconds,
        Integer stepSeconds
) {
    public PrometheusProperties {
        if (url == null || url.isBlank()) {
            url = "http://localhost:9090";
        }
        if (windowPaddingSeconds == null) {
            windowPaddingSeconds = 60;
        }
        if (stepSeconds == null) {
            stepSeconds = 5;
        }
    }
}
