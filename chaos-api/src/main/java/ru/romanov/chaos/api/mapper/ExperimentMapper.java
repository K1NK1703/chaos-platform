package ru.romanov.chaos.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.db.entity.ExperimentRecord;
import ru.romanov.chaos.spec.model.ExperimentRequest;
import ru.romanov.chaos.spec.model.ExperimentResponse;

import java.util.List;

@Mapper(config = DefaultMapper.class)
public interface ExperimentMapper {

    @Mapping(source = "id", target = "experimentId")
    @Mapping(source = "deployment.id", target = "deploymentId")
    ExperimentResponse toResponse(ExperimentRecord record);

    List<ExperimentResponse> toResponseList(List<ExperimentRecord> records);

    @Mapping(target = "deploymentId", ignore = true)
    @Mapping(target = "namespace", ignore = true)
    ExperimentParams toParams(ExperimentRequest request);
}