package ru.romanov.chaos.api.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.romanov.chaos.api.model.entity.DeploymentRecord;

public interface DeploymentRepository extends JpaRepository<DeploymentRecord, String> {
}
