package ru.romanov.chaos.api.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.dto.DeploymentResponse;
import ru.romanov.chaos.api.service.DeploymentService;

@RestController
@RequestMapping("/api/v1/chaos")
@RequiredArgsConstructor
public class DockerComposeController {

    private final DeploymentService deploymentService;

    @PostMapping(value = "/deploy", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DeploymentResponse> deploy(@RequestParam("file") MultipartFile file) {
        DeploymentResponse response = deploymentService.deployFromCompose(file);
        return ResponseEntity.accepted().body(response);
    }
}
