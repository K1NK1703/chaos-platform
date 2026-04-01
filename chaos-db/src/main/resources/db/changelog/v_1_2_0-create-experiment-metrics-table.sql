--liquibase formatted sql

--changeset romanov:v1.2.0-create-experiment-metrics-table
CREATE TABLE experiment_metrics
(
    metric_id     UUID                     NOT NULL,
    experiment_id UUID                     NOT NULL,
    metric_name   VARCHAR(100)             NOT NULL,
    metric_value  DOUBLE PRECISION         NOT NULL,
    recorded_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_experiment_metrics PRIMARY KEY (metric_id),
    CONSTRAINT fk_metrics_experiment FOREIGN KEY (experiment_id) REFERENCES experiment (experiment_id)
);

CREATE INDEX idx_metrics_experiment_id ON experiment_metrics (experiment_id);
