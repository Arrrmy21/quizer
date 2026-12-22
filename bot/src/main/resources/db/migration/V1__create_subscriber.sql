CREATE TABLE subscriber (
    chat_id      BIGINT PRIMARY KEY,
    username     VARCHAR(64),
    time_zone    VARCHAR(64),
    send_time    TIME,
    next_send_at TIMESTAMPTZ,
    dialog_state VARCHAR(32) NOT NULL,
    active       BOOLEAN     NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_subscriber_due ON subscriber (next_send_at) WHERE active;

-- topic_id refers to a backend topic; there is no cross-schema foreign key (ADR-0001).
CREATE TABLE subscriber_topic (
    chat_id  BIGINT NOT NULL REFERENCES subscriber (chat_id) ON DELETE CASCADE,
    topic_id BIGINT NOT NULL,
    PRIMARY KEY (chat_id, topic_id)
);
