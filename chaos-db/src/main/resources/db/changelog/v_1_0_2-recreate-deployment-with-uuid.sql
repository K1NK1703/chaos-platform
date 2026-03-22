DROP TABLE IF EXISTS deployment;

CREATE TABLE deployment
(
    deployment_id  UUID         NOT NULL,
    namespace_name VARCHAR(255) NOT NULL,
    status         VARCHAR(50)  NOT NULL,
    compose_body   TEXT,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_deployment PRIMARY KEY (deployment_id),
    CONSTRAINT uq_deployment_namespace UNIQUE (namespace_name)
);
