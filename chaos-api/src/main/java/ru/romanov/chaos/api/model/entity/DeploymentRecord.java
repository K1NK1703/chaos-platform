package ru.romanov.chaos.api.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "deployment")
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentRecord {

    @Id
    private String deploymentId;

    private String status;

    @Column(columnDefinition = "text")
    private String composeBody;

}
