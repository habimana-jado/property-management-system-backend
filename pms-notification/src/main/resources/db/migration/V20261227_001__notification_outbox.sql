-- Messages waiting to be sent (and a short history of what was sent or failed).
CREATE TABLE notification_outbox (
    id              uuid PRIMARY KEY,
    hotel_id        uuid REFERENCES hotels (id),
    channel         varchar(20)  NOT NULL CHECK (channel IN ('EMAIL')),
    recipient       varchar(255) NOT NULL,
    template_code   varchar(60)  NOT NULL,
    locale          varchar(10)  NOT NULL,
    status          varchar(20)  NOT NULL CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED')),
    attempts        integer      NOT NULL DEFAULT 0,
    next_attempt_at timestamptz  NOT NULL,
    last_error      varchar(500),
    created_at      timestamptz  NOT NULL,
    updated_at      timestamptz  NOT NULL,
    sent_at         timestamptz
);
CREATE INDEX idx_notification_outbox_due ON notification_outbox (status, next_attempt_at);
CREATE INDEX idx_notification_outbox_sent ON notification_outbox (sent_at);

-- The values a message is rendered from. They may contain one-time links, so they are deleted once the message is sent.
CREATE TABLE notification_outbox_param (
    outbox_id   uuid         NOT NULL REFERENCES notification_outbox (id) ON DELETE CASCADE,
    param_name  varchar(60)  NOT NULL,
    param_value text         NOT NULL,
    PRIMARY KEY (outbox_id, param_name)
);
