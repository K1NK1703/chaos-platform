package ru.romanov.chaos.api.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import ru.romanov.chaos.api.model.enums.DeploymentStatus;

import java.util.UUID;

public record DeploymentResponse(

        @JsonProperty("deploymentId")
        UUID id,

        @JsonProperty("namespaceName")
        String namespaceName,

        @JsonProperty("status")
        DeploymentStatus status,

        @JsonProperty("message")
        String message

) {}
