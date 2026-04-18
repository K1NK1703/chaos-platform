package ru.romanov.chaos.db.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.romanov.chaos.db.entity.ExperimentMetricRecord;

import java.util.List;
import java.util.UUID;

@Repository
public interface ExperimentMetricRepository extends JpaRepository<ExperimentMetricRecord, UUID> {

    List<ExperimentMetricRecord> findByExperimentId(UUID experimentId);

    List<ExperimentMetricRecord> findByExperimentDeploymentIdOrderByRecordedAtDesc(UUID deploymentId);
}
