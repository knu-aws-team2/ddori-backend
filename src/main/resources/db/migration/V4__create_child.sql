CREATE TABLE child (
    id                   BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    guardian_id          BIGINT      NOT NULL,
    name                 VARCHAR(20) NOT NULL,
    link_code            VARCHAR(6),
    link_code_expires_at TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL,
    updated_at           TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_child_guardian FOREIGN KEY (guardian_id) REFERENCES guardian (id),
    CONSTRAINT uk_child_link_code UNIQUE (link_code)
);

-- PostgreSQL은 외래 키 컬럼에 인덱스를 자동으로 만들지 않는다.
-- "보호자의 아이 목록"을 guardian_id로 자주 찾으므로 직접 만든다.
CREATE INDEX idx_child_guardian_id ON child (guardian_id);
