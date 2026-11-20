CREATE TABLE guardian (
    id         BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    login_id   VARCHAR(20)  NOT NULL,
    password   VARCHAR(100) NOT NULL,
    name       VARCHAR(20)  NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_guardian_login_id UNIQUE (login_id)
);
