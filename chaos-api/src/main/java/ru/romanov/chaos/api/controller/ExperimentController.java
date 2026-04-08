package ru.romanov.chaos.api.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.romanov.chaos.api.service.ExperimentService;
import ru.romanov.chaos.spec.api.ExperimentsApi;
import ru.romanov.chaos.spec.model.ExperimentRequest;
import ru.romanov.chaos.spec.model.ExperimentResponse;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class ExperimentController implements ExperimentsApi {

    private final ExperimentService experimentService;

    @Override
    public ResponseEntity<ExperimentResponse> submitExperiment(ExperimentRequest experimentRequest) {
        return ResponseEntity.accepted().body(
                experimentService.submitExperiment(experimentRequest));
    }

    @Override
    public ResponseEntity<List<ExperimentResponse>> getAllExperiments(UUID deploymentId) {
        if (deploymentId != null) {
            return ResponseEntity.ok(
                    experimentService.getExperimentsByDeploymentId(deploymentId));
        }
        return ResponseEntity.ok(experimentService.getAllExperiments());
    }

    @Override
    public ResponseEntity<ExperimentResponse> getExperimentById(UUID id) {
        return ResponseEntity.ok(experimentService.getExperimentById(id));
    }
}
