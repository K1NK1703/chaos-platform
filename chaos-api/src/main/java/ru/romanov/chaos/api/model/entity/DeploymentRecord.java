package ru.romanov.chaos.api.model.entity;

import jakarta.persistence.*;
import lombok.*;
import ru.romanov.chaos.api.model.enums.DeploymentStatus;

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
