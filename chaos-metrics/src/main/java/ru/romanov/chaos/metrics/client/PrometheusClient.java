package ru.romanov.chaos.metrics.client;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import ru.romanov.chaos.metrics.config.PrometheusProperties;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class PrometheusClient {

    private final WebClient prometheusWebClient;
    private final PrometheusProperties properties;

    public List<PrometheusSample> queryRange(String promQL, Instant start, Instant end, int stepSeconds) {
        URI uri = URI.create(baseUrl() + "/api/v1/query_range"
                + "?query=" + encode(promQL)
                + "&start=" + start.getEpochSecond()
                + "&end=" + end.getEpochSecond()
                + "&step=" + stepSeconds + "s");

        JsonNode response = prometheusWebClient.get()
                .uri(uri)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .block();

        return parseRangeResponse(response);
    }

    public Double queryScalar(String promQL, Instant at) {
        URI uri = URI.create(baseUrl() + "/api/v1/query"
                + "?query=" + encode(promQL)
                + "&time=" + at.getEpochSecond());

        JsonNode response = prometheusWebClient.get()
                .uri(uri)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .block();

        return parseScalarResponse(response);
    }

    private String baseUrl() {
        String url = properties.url();
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private List<PrometheusSample> parseRangeResponse(JsonNode response) {
        List<PrometheusSample> samples = new ArrayList<>();
        if (response == null || !"success".equals(response.path("status").asText())) {
            log.warn("Prometheus query_range failed: {}", response);
            return samples;
        }
        JsonNode result = response.path("data").path("result");
        if (!result.isArray() || result.isEmpty()) {
            return samples;
        }
        // Берём первый series (подразумеваем уникальный instance по фильтру).
        JsonNode values = result.get(0).path("values");
        for (JsonNode pair : values) {
            if (pair.isArray() && pair.size() == 2) {
                samples.add(new PrometheusSample(
                        pair.get(0).asDouble(),
                        parseValue(pair.get(1).asText())
                ));
            }
        }
        return samples;
    }

    private Double parseScalarResponse(JsonNode response) {
        if (response == null || !"success".equals(response.path("status").asText())) {
            return null;
        }
        JsonNode result = response.path("data").path("result");
        if (!result.isArray() || result.isEmpty()) {
            return null;
        }
        JsonNode value = result.get(0).path("value");
        if (value.isArray() && value.size() == 2) {
            return parseValue(value.get(1).asText());
        }
        return null;
    }

    private double parseValue(String text) {
        if ("NaN".equals(text) || "+Inf".equals(text) || "-Inf".equals(text)) {
            return 0.0;
        }
        return Double.parseDouble(text);
    }
}
