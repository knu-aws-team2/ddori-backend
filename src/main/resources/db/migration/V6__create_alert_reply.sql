CREATE TABLE alert_reply (
    id              BIGINT           GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    child_id        BIGINT           NOT NULL,
    alert_id        BIGINT           NOT NULL,
    status          VARCHAR(10)      NOT NULL,
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    accuracy_meters DOUBLE PRECISION,
    responded_at    TIMESTAMPTZ      NOT NULL,
    created_at      TIMESTAMPTZ      NOT NULL,
    updated_at      TIMESTAMPTZ      NOT NULL,
    CONSTRAINT fk_alert_reply_child FOREIGN KEY (child_id) REFERENCES child (id),
    CONSTRAINT fk_alert_reply_alert FOREIGN KEY (alert_id) REFERENCES disaster_alert (id),
    -- 아이 한 명은 알림 하나에 한 줄만 갖는다. 마지막 응답이 지금 상태다.
    CONSTRAINT uk_alert_reply_child_alert UNIQUE (child_id, alert_id),
    CONSTRAINT ck_alert_reply_status CHECK (status IN ('SAFE', 'HELP')),
    -- 위도와 경도는 둘 다 있거나 둘 다 없다.
    CONSTRAINT ck_alert_reply_location_pair CHECK ((latitude IS NULL) = (longitude IS NULL)),
    -- 위치는 "도와줘요"(HELP)에만 붙는다.
    CONSTRAINT ck_alert_reply_location_help_only CHECK (
        status = 'HELP' OR (latitude IS NULL AND longitude IS NULL AND accuracy_meters IS NULL)),
    CONSTRAINT ck_alert_reply_latitude CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_alert_reply_longitude CHECK (longitude BETWEEN -180 AND 180)
);

-- PostgreSQL은 외래 키 컬럼에 인덱스를 자동으로 만들지 않는다.
-- (child_id, alert_id)는 UNIQUE 인덱스가 이미 덮으므로 alert_id만 만든다.
CREATE INDEX idx_alert_reply_alert_id ON alert_reply (alert_id);
