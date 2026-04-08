package ru.romanov.chaos.api.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.romanov.chaos.spec.model.ExperimentRequest;
import ru.romanov.chaos.spec.model.ExperimentResponse;
import ru.romanov.chaos.api.exception.ChaosNotFoundException;
import ru.romanov.chaos.api.mapper.ExperimentMapper;
import ru.romanov.chaos.api.service.ExperimentService;
import ru.romanov.chaos.api.util.constants.ErrorMessages;
import ru.romanov.chaos.core.runner.ExperimentRunner;
import ru.romanov.chaos.db.entity.ExperimentRecord;
import ru.romanov.chaos.db.repository.ExperimentRepository;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ExperimentServiceImpl implements ExperimentService {

    private final ExperimentRunner experimentRunner;
    private final ExperimentRepository experimentRepository;
    private final ExperimentMapper experimentMapper;

    @Override
    public ExperimentResponse submitExperiment(ExperimentRequest request) {
        UUID experimentId = experimentRunner.submit(
                request.getDeploymentId(),
                ru.romanov.chaos.db.enums.ExperimentType.valueOf(request.getType().name()),
                experimentMapper.toParams(request));

        ExperimentRecord record = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ChaosNotFoundException(
                        ErrorMessages.EXPERIMENT_NOT_FOUND + experimentId));

        return experimentMapper.toResponse(record);
    }

    @Override
    public List<ExperimentResponse> getAllExperiments() {
        return experimentMapper.toResponseList(experimentRepository.findAll());
    }

    @Override
    public ExperimentResponse getExperimentById(UUID id) {
        return experimentRepository.findById(id)
                .map(experimentMapper::toResponse)
                .orElseThrow(() -> new ChaosNotFoundException(
                        ErrorMessages.EXPERIMENT_NOT_FOUND + id));
    }

    @Override
    public List<ExperimentResponse> getExperimentsByDeploymentId(UUID deploymentId) {
        return experimentMapper.toResponseList(
                experimentRepository.findByDeploymentId(deploymentId));
    }
}
