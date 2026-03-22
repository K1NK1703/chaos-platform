package ru.romanov.chaos.api.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.romanov.chaos.api.model.entity.DeploymentRecord;

import java.util.UUID;

@Repository
public interface DeploymentRepository extends JpaRepository<DeploymentRecord, UUID> {
}
