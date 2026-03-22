package ru.romanov.chaos.api.service.impl;

import io.kubernetes.client.openapi.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.config.DockerComposeParser;
import ru.romanov.chaos.api.config.KubernetesDeployer;
import ru.romanov.chaos.api.dto.response.DeploymentListResponse;
import ru.romanov.chaos.api.dto.response.DeploymentResponse;
import ru.romanov.chaos.api.exception.ChaosDeploymentException;
import ru.romanov.chaos.api.exception.ChaosNamespaceDeletionException;
import ru.romanov.chaos.api.exception.ChaosNotFoundException;
import ru.romanov.chaos.api.model.ComposeModel;
import ru.romanov.chaos.api.model.entity.DeploymentRecord;
import ru.romanov.chaos.api.model.enums.DeploymentStatus;
import ru.romanov.chaos.api.repository.DeploymentRepository;
import ru.romanov.chaos.api.service.DeploymentService;
import ru.romanov.chaos.api.util.ClockUtil;
import ru.romanov.chaos.api.util.constants.ErrorMessages;
import ru.romanov.chaos.api.validation.ComposeFileValidator;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeploymentServiceImpl implements DeploymentService {

    private final DockerComposeParser parser;
    private final KubernetesDeployer deployer;
    private final ComposeFileValidator fileValidator;
    private final DeploymentRepository deploymentRepository;

    @Transactional
    @Override
    public DeploymentResponse deployFromCompose(MultipartFile file) {
        fileValidator.validate(file);
        try {
            String yaml = new String(file.getBytes());
            ComposeModel model = parser.parse(yaml);
            String namespaceName = deployer.deploy(model);

            LocalDateTime now = ClockUtil.now();
            DeploymentRecord record = new DeploymentRecord(null, namespaceName, DeploymentStatus.RUNNING, yaml, now, now);
            record = deploymentRepository.save(record);

            return new DeploymentResponse(record.getId(), namespaceName, DeploymentStatus.RUNNING,
                    "Compose accepted, namespace created: " + namespaceName);

        } catch (IOException | ApiException e) {
            throw new ChaosDeploymentException(ErrorMessages.DEPLOYMENT_FAILED, e);
        }
    }

    @Override
    public List<DeploymentListResponse> getAllDeployments() {
        return deploymentRepository.findAll().stream()
                .map(this::toListResponse)
                .toList();
    }

    @Override
    public DeploymentListResponse getDeploymentById(UUID id) {
        return deploymentRepository.findById(id)
                .map(this::toListResponse)
                .orElseThrow(() -> new ChaosNotFoundException(ErrorMessages.DEPLOYMENT_NOT_FOUND + id));
    }

    @Transactional
    @Override
    public void deleteDeployment(UUID id) {
        DeploymentRecord record = deploymentRepository.findById(id)
                .orElseThrow(() -> new ChaosNotFoundException(ErrorMessages.DEPLOYMENT_NOT_FOUND + id));

        record.setStatus(DeploymentStatus.DELETING);
        record.setUpdatedAt(ClockUtil.now());
        deploymentRepository.save(record);

        try {
            deployer.deleteNamespace(record.getNamespaceName());
        } catch (ApiException e) {
            record.setStatus(DeploymentStatus.FAILED);
            record.setUpdatedAt(ClockUtil.now());
            deploymentRepository.save(record);
            throw new ChaosNamespaceDeletionException(
                    ErrorMessages.NAMESPACE_DELETION_FAILED + record.getNamespaceName(), e);
        }

        record.setStatus(DeploymentStatus.DELETED);
        record.setUpdatedAt(ClockUtil.now());
        deploymentRepository.save(record);
    }

    private DeploymentListResponse toListResponse(DeploymentRecord r) {
        return new DeploymentListResponse(r.getId(), r.getNamespaceName(), r.getStatus(),
                r.getCreatedAt(), r.getUpdatedAt());
    }
}
