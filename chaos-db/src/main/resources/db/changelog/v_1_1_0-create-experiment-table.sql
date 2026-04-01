--liquibase formatted sql

--changeset romanov:v1.1.0-create-experiment-table
CREATE TABLE experiment
(
    experiment_id UUID                     NOT NULL,
    deployment_id UUID                     NOT NULL,
    type          VARCHAR(50)              NOT NULL,
    status        VARCHAR(30)              NOT NULL,
    started_at    TIMESTAMP WITH TIME ZONE,
    finished_at   TIMESTAMP WITH TIME ZONE,
    result        TEXT,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_experiment PRIMARY KEY (experiment_id),
    CONSTRAINT fk_experiment_deployment FOREIGN KEY (deployment_id) REFERENCES deployment (deployment_id)
);

CREATE INDEX idx_experiment_deployment_id ON experiment (deployment_id);
CREATE INDEX idx_experiment_status ON experiment (status);
