package ru.romanov.chaos.api.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.service.DeploymentService;
import ru.romanov.chaos.spec.api.DeploymentsApi;
import ru.romanov.chaos.spec.model.DeploymentListResponse;
import ru.romanov.chaos.spec.model.DeploymentResponse;
import ru.romanov.chaos.spec.model.PodInfo;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class DockerComposeController implements DeploymentsApi {

    private final DeploymentService deploymentService;

    @Override
    public ResponseEntity<DeploymentResponse> deployCompose(MultipartFile file,
                                                            String healthCheckPath,
                                                            Integer healthCheckPort,
                                                            String metricsPath) {
        return ResponseEntity.accepted().body(
                deploymentService.deployFromCompose(file, healthCheckPath, healthCheckPort, metricsPath));
    }

    @Override
    public ResponseEntity<List<DeploymentListResponse>> getAllDeployments() {
        return ResponseEntity.ok(deploymentService.getAllDeployments());
    }

    @Override
    public ResponseEntity<DeploymentListResponse> getDeploymentById(UUID id) {
        return ResponseEntity.ok(deploymentService.getDeploymentById(id));
    }

    @Override
    public ResponseEntity<Void> deleteDeployment(UUID id) {
        deploymentService.deleteDeployment(id);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<List<PodInfo>> getDeploymentPods(UUID id) {
        return ResponseEntity.ok(deploymentService.getDeploymentPods(id));
    }
}
