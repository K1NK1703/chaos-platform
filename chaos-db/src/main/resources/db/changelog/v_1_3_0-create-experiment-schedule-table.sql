CREATE TABLE experiment_schedule (
    schedule_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    deployment_id   UUID         NOT NULL REFERENCES deployment(deployment_id),
    type            VARCHAR(50)  NOT NULL,
    cron_expression VARCHAR(100) NOT NULL,
    enabled         BOOLEAN      NOT NULL DEFAULT true,
    target_pod      VARCHAR(255),
    duration_seconds INTEGER     NOT NULL DEFAULT 30,
    cpu_load        VARCHAR(20),
    memory_load     VARCHAR(20),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_schedule_deployment_id ON experiment_schedule(deployment_id);
CREATE INDEX idx_schedule_enabled ON experiment_schedule(enabled);
