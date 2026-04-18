package ru.romanov.chaos.api.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.romanov.chaos.api.exception.ChaosNotFoundException;
import ru.romanov.chaos.api.mapper.MetricsMapper;
import ru.romanov.chaos.api.util.constants.ErrorMessages;
import ru.romanov.chaos.db.repository.DeploymentRepository;
import ru.romanov.chaos.metrics.service.MetricsQueryService;
import ru.romanov.chaos.spec.model.ExperimentMetricsItem;
import ru.romanov.chaos.spec.model.MetricsResponse;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MetricsQueryFacade {

    private final MetricsQueryService metricsQueryService;
    private final DeploymentRepository deploymentRepository;
    private final MetricsMapper metricsMapper;

    public MetricsResponse getByDeploymentId(UUID deploymentId) {
        if (!deploymentRepository.existsById(deploymentId)) {
            throw new ChaosNotFoundException(ErrorMessages.DEPLOYMENT_NOT_FOUND + deploymentId);
        }
        List<ExperimentMetricsItem> items = metricsQueryService.findByDeploymentId(deploymentId).stream()
                .map(metricsMapper::toItem)
                .toList();
        MetricsResponse response = new MetricsResponse();
        response.setDeploymentId(deploymentId);
        response.setItems(items);
        return response;
    }
}
