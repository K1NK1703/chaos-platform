package ru.romanov.chaos.api.service;

import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.spec.model.DeploymentListResponse;
import ru.romanov.chaos.spec.model.DeploymentResponse;
import ru.romanov.chaos.spec.model.PodInfo;

import java.util.List;
import java.util.UUID;

public interface DeploymentService {

    DeploymentResponse deployFromCompose(MultipartFile file,
                                         String healthCheckPath,
                                         Integer healthCheckPort,
                                         String metricsPath);

    List<DeploymentListResponse> getAllDeployments();

    DeploymentListResponse getDeploymentById(UUID id);

    void deleteDeployment(UUID id);

    List<PodInfo> getDeploymentPods(UUID id);
}