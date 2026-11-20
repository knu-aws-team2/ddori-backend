CREATE TABLE disaster_alert (
    id             BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    serial_number  VARCHAR(50) NOT NULL,
    message        TEXT        NOT NULL,
    region_name    TEXT        NOT NULL,
    emergency_step VARCHAR(20) NOT NULL,
    disaster_type  VARCHAR(30) NOT NULL,
    issued_at      TIMESTAMPTZ NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL,
    updated_at     TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_disaster_alert_serial_number UNIQUE (serial_number)
);
