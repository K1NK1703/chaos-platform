package ru.romanov.chaos.db.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import ru.romanov.chaos.db.enums.ExperimentType;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "experiment_schedule")
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class ExperimentScheduleRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "schedule_id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deployment_id", nullable = false)
    @ToString.Exclude
    private DeploymentRecord deployment;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    private ExperimentType type;

    @Column(name = "cron_expression", nullable = false, length = 100)
    private String cronExpression;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "target_pod")
    private String targetPod;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(name = "cpu_load", length = 20)
    private String cpuLoad;

    @Column(name = "memory_load", length = 20)
    private String memoryLoad;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
    
}
