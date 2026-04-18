package ru.romanov.chaos.api.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.romanov.chaos.api.service.MetricsQueryFacade;
import ru.romanov.chaos.spec.api.MetricsApi;
import ru.romanov.chaos.spec.model.MetricsResponse;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class MetricsController implements MetricsApi {

    private final MetricsQueryFacade metricsFacade;

    @Override
    public ResponseEntity<MetricsResponse> getMetricsByDeployment(UUID deploymentId) {
        return ResponseEntity.ok(metricsFacade.getByDeploymentId(deploymentId));
    }
}
