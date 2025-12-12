package ru.romanov.chaos.api.service.impl;

import io.kubernetes.client.openapi.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.config.DockerComposeParser;
import ru.romanov.chaos.api.config.DockerImagePuller;
import ru.romanov.chaos.api.config.KubernetesDeployer;
import ru.romanov.chaos.api.dto.DeploymentResponse;
import ru.romanov.chaos.api.model.ComposeModel;
import ru.romanov.chaos.api.model.ComposeServiceModel;
import ru.romanov.chaos.api.model.entity.DeploymentRecord;
import ru.romanov.chaos.api.repository.DeploymentRepository;
import ru.romanov.chaos.api.service.DeploymentService;

import java.io.IOException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DeploymentServiceImpl implements DeploymentService {

    private final DockerComposeParser parser;
    private final DockerImagePuller puller;
    private final KubernetesDeployer deployer;

    private final DeploymentRepository repo;

    @Transactional
    @Override
    public DeploymentResponse deployFromCompose(MultipartFile file) {
        try {
            String yaml = new String(file.getBytes());

            ComposeModel model = parser.parse(yaml);

            List<String> images = model.getServices().values().stream()
                    .map(ComposeServiceModel::getImage)
                    .toList();

            puller.pullAll(images);

            String ns = deployer.deploy(model);

            repo.save(new DeploymentRecord(ns, "RUNNING", yaml));

            return new DeploymentResponse(ns, "ACCEPTED",
                    "Compose accepted, namespace created: " + ns);

        } catch (IOException | ApiException e) {
            throw new RuntimeException("Deployment failed", e);
        }
    }
}
