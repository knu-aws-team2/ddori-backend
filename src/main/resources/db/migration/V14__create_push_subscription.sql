CREATE TABLE push_subscription (
    id          BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    endpoint    TEXT         NOT NULL,
    p256dh      VARCHAR(255) NOT NULL,
    auth        VARCHAR(255) NOT NULL,
    child_id    BIGINT,
    guardian_id BIGINT,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_push_subscription_endpoint UNIQUE (endpoint),
    CONSTRAINT fk_push_subscription_child FOREIGN KEY (child_id) REFERENCES child (id),
    CONSTRAINT fk_push_subscription_guardian FOREIGN KEY (guardian_id) REFERENCES guardian (id),
    -- 아이 구독과 보호자 구독 중 정확히 한쪽만 채운다.
    CONSTRAINT ck_push_subscription_owner CHECK (
        (child_id IS NOT NULL AND guardian_id IS NULL)
        OR (child_id IS NULL AND guardian_id IS NOT NULL)
    )
);

CREATE INDEX idx_push_subscription_child_id ON push_subscription (child_id);
CREATE INDEX idx_push_subscription_guardian_id ON push_subscription (guardian_id);
