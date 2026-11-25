CREATE TABLE alert_reminder (
    id               BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    alert_id         BIGINT       NOT NULL,
    child_id         BIGINT       NOT NULL,
    remind_count     SMALLINT     NOT NULL DEFAULT 0,
    -- 첫 재알림을 보낸 시각. 재알림 전에는 비어 있다.
    no_response_at   TIMESTAMPTZ,
    last_reminded_at TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_alert_reminder_alert FOREIGN KEY (alert_id) REFERENCES disaster_alert (id),
    CONSTRAINT fk_alert_reminder_child FOREIGN KEY (child_id) REFERENCES child (id),
    -- 알림 하나에 아이 한 명은 한 줄만 갖는다.
    CONSTRAINT uk_alert_reminder_alert_child UNIQUE (alert_id, child_id),
    CONSTRAINT ck_alert_reminder_remind_count CHECK (remind_count >= 0)
);

-- (alert_id, child_id)는 UNIQUE 인덱스가 이미 덮으므로 child_id만 만든다.
CREATE INDEX idx_alert_reminder_child_id ON alert_reminder (child_id);
