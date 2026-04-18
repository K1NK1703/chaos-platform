package ru.romanov.chaos.metrics.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.DefaultUriBuilderFactory;

@Configuration
@EnableAsync
@EnableConfigurationProperties(PrometheusProperties.class)
public class ChaosMetricsConfig {

    @Bean
    public WebClient prometheusWebClient(PrometheusProperties properties) {
        DefaultUriBuilderFactory factory = new DefaultUriBuilderFactory(properties.url());
        factory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.VALUES_ONLY);
        return WebClient.builder()
                .uriBuilderFactory(factory)
                .build();
    }
}
