package ru.romanov.chaos.db.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import ru.romanov.chaos.db.enums.DeploymentStatus;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "deployment")
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "deployment_id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "namespace_name", nullable = false, unique = true)
    private String namespaceName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private DeploymentStatus status;

    @Column(name = "compose_body", columnDefinition = "TEXT")
    private String composeBody;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

}
