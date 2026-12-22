CREATE TABLE question (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    topic_id    BIGINT      NOT NULL REFERENCES topic (id),
    text        TEXT        NOT NULL CHECK (btrim(text) <> ''),
    explanation TEXT        NOT NULL CHECK (btrim(explanation) <> ''),
    version     BIGINT      NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_question_topic_id ON question (topic_id);

CREATE TABLE answer_option (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    question_id BIGINT   NOT NULL REFERENCES question (id) ON DELETE CASCADE,
    text        TEXT     NOT NULL CHECK (btrim(text) <> ''),
    correct     BOOLEAN  NOT NULL,
    position    INTEGER  NOT NULL,
    CONSTRAINT uq_answer_option_position UNIQUE (question_id, position)
);

-- At most one correct option per question; "at least one" is enforced by the service.
CREATE UNIQUE INDEX ux_answer_option_one_correct ON answer_option (question_id) WHERE correct;
