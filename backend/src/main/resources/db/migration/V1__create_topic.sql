CREATE TABLE topic (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parent_id  BIGINT REFERENCES topic (id),
    name       VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    -- NULLS NOT DISTINCT makes root names (parent_id IS NULL) unique as well.
    CONSTRAINT uq_topic_parent_name UNIQUE NULLS NOT DISTINCT (parent_id, name),
    CONSTRAINT ck_topic_name CHECK (btrim(name) <> '' AND position('/' IN name) = 0)
);

CREATE INDEX ix_topic_parent_id ON topic (parent_id);
