package ru.romanov.chaos.api.dto;

public record DeploymentResponse(

        String deploymentId,

        String status,

        String message

) {}
