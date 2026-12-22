-- One row per answered question message (ADR-0007). Deleted together with the subscriber.
CREATE TABLE answer (
    id            BIGSERIAL    PRIMARY KEY,
    chat_id       BIGINT       NOT NULL REFERENCES subscriber (chat_id) ON DELETE CASCADE,
    message_id    INTEGER      NOT NULL,
    question_id   BIGINT       NOT NULL,
    -- Short copy of the question text, so history survives edits and deletions in the backend.
    question_text VARCHAR(200) NOT NULL,
    correct       BOOLEAN      NOT NULL,
    answered_at   TIMESTAMPTZ  NOT NULL,
    -- Only the first tap on a message counts.
    CONSTRAINT answer_chat_message_uq UNIQUE (chat_id, message_id)
);

CREATE INDEX answer_chat_answered_at_idx ON answer (chat_id, answered_at DESC);
