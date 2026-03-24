CREATE TABLE item
(
    item_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(255)             NOT NULL,
    description VARCHAR(1000),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
