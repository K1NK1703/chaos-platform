package ru.romanov.chaos.api.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.dto.response.DeploymentListResponse;
import ru.romanov.chaos.api.dto.response.DeploymentResponse;
import ru.romanov.chaos.api.service.DeploymentService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chaos")
@RequiredArgsConstructor
public class DockerComposeController {

    private final DeploymentService deploymentService;

    @PostMapping(value = "/deployments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DeploymentResponse> deploy(
            @RequestParam("file") MultipartFile file
    ) {
        DeploymentResponse responseBody = deploymentService.deployFromCompose(file);
        return ResponseEntity.accepted().body(responseBody);
    }

    @GetMapping("/deployments")
    public ResponseEntity<List<DeploymentListResponse>> getAllDeployments() {
        return ResponseEntity.ok(deploymentService.getAllDeployments());
    }

    @GetMapping("/deployments/{id}")
    public ResponseEntity<DeploymentListResponse> getDeployment(@PathVariable UUID id) {
        return ResponseEntity.ok(deploymentService.getDeploymentById(id));
    }

    @DeleteMapping("/deployments/{id}")
    public ResponseEntity<Void> deleteDeployment(@PathVariable UUID id) {
        deploymentService.deleteDeployment(id);
        return ResponseEntity.noContent().build();
    }
}
