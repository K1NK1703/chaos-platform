package ru.romanov.chaos.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.romanov.chaos.db.entity.DeploymentRecord;
import ru.romanov.chaos.spec.model.DeploymentListResponse;

import java.util.List;

@Mapper(config = DefaultMapper.class)
public interface DeploymentMapper {

    @Mapping(source = "id", target = "deploymentId")
    DeploymentListResponse toListResponse(DeploymentRecord record);

    List<DeploymentListResponse> toListResponseList(List<DeploymentRecord> records);
}