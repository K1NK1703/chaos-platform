package ru.romanov.chaos.api.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import ru.romanov.chaos.api.model.enums.DeploymentStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record DeploymentListResponse(

        @JsonProperty("deploymentId")
        UUID id,

        @JsonProperty("namespaceName")
        String namespaceName,

        @JsonProperty("status")
        DeploymentStatus status,

        @JsonProperty("createdAt")
        LocalDateTime createdAt,

        @JsonProperty("updatedAt")
        LocalDateTime updatedAt

) {}
