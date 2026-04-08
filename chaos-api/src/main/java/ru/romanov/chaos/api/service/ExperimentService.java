package ru.romanov.chaos.api.service;

import ru.romanov.chaos.spec.model.ExperimentRequest;
import ru.romanov.chaos.spec.model.ExperimentResponse;

import java.util.List;
import java.util.UUID;

public interface ExperimentService {

    ExperimentResponse submitExperiment(ExperimentRequest request);

    List<ExperimentResponse> getAllExperiments();

    ExperimentResponse getExperimentById(UUID id);

    List<ExperimentResponse> getExperimentsByDeploymentId(UUID deploymentId);
}