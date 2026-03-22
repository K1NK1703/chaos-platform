package ru.romanov.chaos.api.service;

import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.dto.response.DeploymentListResponse;
import ru.romanov.chaos.api.dto.response.DeploymentResponse;

import java.util.List;
import java.util.UUID;

public interface DeploymentService {

    DeploymentResponse deployFromCompose(MultipartFile file);

    List<DeploymentListResponse> getAllDeployments();

    DeploymentListResponse getDeploymentById(UUID id);

    void deleteDeployment(UUID id);

}
