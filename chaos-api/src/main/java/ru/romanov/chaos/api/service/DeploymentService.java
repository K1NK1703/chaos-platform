package ru.romanov.chaos.api.service;

import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.dto.DeploymentResponse;

public interface DeploymentService {

    DeploymentResponse deployFromCompose(MultipartFile file);

}
