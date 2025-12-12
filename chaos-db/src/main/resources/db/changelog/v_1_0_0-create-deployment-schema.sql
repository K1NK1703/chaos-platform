CREATE TABLE IF NOT EXISTS deployment
(
    deployment_id VARCHAR(255) NOT NULL,
    status        VARCHAR(50)  NOT NULL,
    compose_body  TEXT,
    CONSTRAINT pk_deployment PRIMARY KEY (deployment_id)
);
