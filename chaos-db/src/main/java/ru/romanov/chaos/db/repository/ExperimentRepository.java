package ru.romanov.chaos.db.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.romanov.chaos.db.entity.ExperimentRecord;

import java.util.List;
import java.util.UUID;

@Repository
public interface ExperimentRepository extends JpaRepository<ExperimentRecord, UUID> {
    List<ExperimentRecord> findByDeploymentId(UUID deploymentId);
}
