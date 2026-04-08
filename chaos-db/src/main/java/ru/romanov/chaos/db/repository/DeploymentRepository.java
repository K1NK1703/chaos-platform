package ru.romanov.chaos.db.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.romanov.chaos.db.entity.DeploymentRecord;

import java.util.UUID;

@Repository
public interface DeploymentRepository extends JpaRepository<DeploymentRecord, UUID> {
}
