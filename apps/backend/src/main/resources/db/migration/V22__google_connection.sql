-- Each business can connect its owner's own Google Calendar (OAuth), instead of the server's service account.
-- The refresh token is stored encrypted (AES-GCM, key GOOGLE_TOKEN_ENCRYPTION_KEY), never in plain text.
CREATE TABLE booking.google_connection (
    id              uuid PRIMARY KEY,
    tenant_id       uuid         NOT NULL REFERENCES booking.tenant (id) ON DELETE CASCADE,
    google_email    varchar(320) NOT NULL,
    refresh_token   text         NOT NULL,
    calendar_id     varchar(300) NOT NULL DEFAULT 'primary',
    calendar_name   varchar(300),
    needs_reconnect boolean      NOT NULL DEFAULT false,
    last_error      varchar(500),
    connected_at    timestamptz  NOT NULL,
    updated_at      timestamptz  NOT NULL,
    CONSTRAINT google_connection_one_per_tenant UNIQUE (tenant_id)
);
