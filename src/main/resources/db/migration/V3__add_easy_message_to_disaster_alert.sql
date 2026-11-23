ALTER TABLE disaster_alert
    ADD COLUMN easy_message      TEXT,
    ADD COLUMN terms             JSONB,
    ADD COLUMN conversion_status VARCHAR(20) NOT NULL DEFAULT 'FAILED',
    ADD COLUMN converted_by      VARCHAR(100);
ALTER TABLE disaster_alert ALTER COLUMN conversion_status DROP DEFAULT;
ALTER TABLE disaster_alert ADD CONSTRAINT ck_disaster_alert_conversion_status
    CHECK (conversion_status IN ('PENDING', 'DONE', 'FAILED'));
ALTER TABLE disaster_alert ADD CONSTRAINT ck_disaster_alert_done_has_message
    CHECK (conversion_status <> 'DONE' OR (easy_message IS NOT NULL AND terms IS NOT NULL));
