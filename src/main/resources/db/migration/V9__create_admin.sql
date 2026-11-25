CREATE TABLE admin (
    id         BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    login_id   VARCHAR(20)  NOT NULL,
    password   VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_admin_login_id UNIQUE (login_id)
);
