package ru.romanov.chaos.core.event;

import ru.romanov.chaos.db.enums.ExperimentStatus;
import ru.romanov.chaos.db.enums.ExperimentType;

import java.time.LocalDateTime;
import java.util.UUID;

public record ExperimentCompletedEvent(
        UUID experimentId,
        UUID deploymentId,
        ExperimentType type,
        ExperimentStatus status,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {}
