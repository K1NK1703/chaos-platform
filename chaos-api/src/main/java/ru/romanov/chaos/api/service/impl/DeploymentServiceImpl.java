package ru.romanov.chaos.api.service.impl;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.V1ContainerStatus;
import io.kubernetes.client.openapi.models.V1Pod;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.config.DockerComposeParser;
import ru.romanov.chaos.api.config.KubernetesDeployer;
import ru.romanov.chaos.api.exception.ChaosDeploymentException;
import ru.romanov.chaos.api.exception.ChaosNamespaceDeletionException;
import ru.romanov.chaos.api.exception.ChaosNotFoundException;
import ru.romanov.chaos.api.mapper.DeploymentMapper;
import ru.romanov.chaos.api.model.ComposeModel;
import ru.romanov.chaos.db.entity.DeploymentRecord;
import ru.romanov.chaos.db.repository.DeploymentRepository;
import ru.romanov.chaos.api.service.DeploymentService;
import ru.romanov.chaos.api.util.ClockUtil;
import ru.romanov.chaos.api.util.constants.ErrorMessages;
import ru.romanov.chaos.api.validation.ComposeFileValidator;
import ru.romanov.chaos.spec.model.DeploymentListResponse;
import ru.romanov.chaos.spec.model.DeploymentResponse;
import ru.romanov.chaos.spec.model.DeploymentStatus;
import ru.romanov.chaos.spec.model.PodInfo;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeploymentServiceImpl implements DeploymentService {

    private final CoreV1Api coreV1Api;
    private final DockerComposeParser parser;
    private final KubernetesDeployer deployer;
    private final DeploymentMapper deploymentMapper;
    private final ComposeFileValidator fileValidator;
    private final DeploymentRepository deploymentRepository;

    @Transactional
    @Override
    public DeploymentResponse deployFromCompose(MultipartFile file,
                                                String healthCheckPath,
                                                Integer healthCheckPort,
                                                String metricsPath) {
        fileValidator.validate(file);
        try {
            String yaml = new String(file.getBytes());
            ComposeModel model = parser.parse(yaml);

            String namespaceName = "chaos-" + UUID.randomUUID().toString().substring(0, 8);

            LocalDateTime now = ClockUtil.now();
            DeploymentRecord record = new DeploymentRecord();
            record.setNamespaceName(namespaceName);
            record.setStatus(ru.romanov.chaos.db.enums.DeploymentStatus.RUNNING);
            record.setComposeBody(yaml);
            record.setHealthCheckPath(healthCheckPath == null || healthCheckPath.isBlank() ? "/" : healthCheckPath);
            record.setHealthCheckPort(healthCheckPort);
            record.setMetricsPath(metricsPath);
            record.setCreatedAt(now);
            record.setUpdatedAt(now);
            record = deploymentRepository.save(record);

            deployer.deploy(model, record.getId(), namespaceName,
                    record.getHealthCheckPath(), healthCheckPort, metricsPath);

            DeploymentResponse response = new DeploymentResponse();
            response.setDeploymentId(record.getId());
            response.setNamespaceName(namespaceName);
            response.setStatus(DeploymentStatus.RUNNING);
            response.setMessage("Compose accepted, namespace created: " + namespaceName);
            return response;

        } catch (IOException | ApiException e) {
            throw new ChaosDeploymentException(ErrorMessages.DEPLOYMENT_FAILED, e);
        }
    }

    @Override
    public List<DeploymentListResponse> getAllDeployments() {
        return deploymentMapper.toListResponseList(deploymentRepository.findAll());
    }

    @Override
    public DeploymentListResponse getDeploymentById(UUID id) {
        return deploymentRepository.findById(id)
                .map(deploymentMapper::toListResponse)
                .orElseThrow(() -> new ChaosNotFoundException(ErrorMessages.DEPLOYMENT_NOT_FOUND + id));
    }

    @Transactional
    @Override
    public void deleteDeployment(UUID id) {
        DeploymentRecord record = deploymentRepository.findById(id)
                .orElseThrow(() -> new ChaosNotFoundException(ErrorMessages.DEPLOYMENT_NOT_FOUND + id));

        record.setStatus(ru.romanov.chaos.db.enums.DeploymentStatus.DELETING);
        record.setUpdatedAt(ClockUtil.now());
        deploymentRepository.save(record);

        try {
            deployer.deleteNamespace(record.getNamespaceName());
        } catch (ApiException e) {
            record.setStatus(ru.romanov.chaos.db.enums.DeploymentStatus.FAILED);
            record.setUpdatedAt(ClockUtil.now());
            deploymentRepository.save(record);
            throw new ChaosNamespaceDeletionException(
                    ErrorMessages.NAMESPACE_DELETION_FAILED + record.getNamespaceName(), e);
        }

        record.setStatus(ru.romanov.chaos.db.enums.DeploymentStatus.DELETED);
        record.setUpdatedAt(ClockUtil.now());
        deploymentRepository.save(record);
    }

    @Override
    public List<PodInfo> getDeploymentPods(UUID id) {
        DeploymentRecord record = deploymentRepository.findById(id)
                .orElseThrow(() -> new ChaosNotFoundException(ErrorMessages.DEPLOYMENT_NOT_FOUND + id));

        if (record.getStatus() == ru.romanov.chaos.db.enums.DeploymentStatus.DELETED) {
            return Collections.emptyList();
        }

        try {
            return coreV1Api.listNamespacedPod(record.getNamespaceName())
                    .execute()
                    .getItems()
                    .stream()
                    .map(DeploymentServiceImpl::toPodInfo)
                    .toList();
        } catch (ApiException e) {
            throw new ChaosDeploymentException(
                    "Failed to list pods in namespace " + record.getNamespaceName(), e);
        }
    }

    private static PodInfo toPodInfo(V1Pod pod) {
        PodInfo info = new PodInfo();
        if (pod.getMetadata() != null) {
            info.setName(pod.getMetadata().getName());
            if (pod.getMetadata().getLabels() != null) {
                info.setAppLabel(pod.getMetadata().getLabels().get("app"));
            }
        }
        if (pod.getStatus() != null) {
            info.setPhase(pod.getStatus().getPhase());
            List<V1ContainerStatus> statuses = pod.getStatus().getContainerStatuses();
            if (statuses != null && !statuses.isEmpty()) {
                info.setReady(statuses.stream().allMatch(V1ContainerStatus::getReady));
                info.setRestartCount(statuses.stream()
                        .mapToInt(V1ContainerStatus::getRestartCount)
                        .sum());
            } else {
                info.setReady(false);
                info.setRestartCount(0);
            }
        }
        return info;
    }
}
