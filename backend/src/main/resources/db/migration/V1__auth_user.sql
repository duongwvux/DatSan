-- Tài khoản và xác thực (TV5). Số phiên bản cần thống nhất với TV2 trước khi merge.
-- Chỉ dùng cú pháp chạy được trên cả PostgreSQL và H2 (test).

CREATE TABLE users (
    id                UUID PRIMARY KEY,
    full_name         VARCHAR(100)             NOT NULL,
    email             VARCHAR(254)             NOT NULL,
    normalized_email  VARCHAR(254)             NOT NULL,
    phone             VARCHAR(20),
    avatar_url        VARCHAR(1024),
    email_verified_at TIMESTAMP WITH TIME ZONE,
    status            VARCHAR(20)              NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_users_normalized_email UNIQUE (normalized_email),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'LOCKED'))
);

CREATE TABLE user_roles (
    user_id UUID        NOT NULL,
    role    VARCHAR(20) NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_user_roles_role CHECK (role IN ('PLAYER', 'OWNER', 'ADMIN'))
);

CREATE TABLE password_credentials (
    user_id             UUID PRIMARY KEY,
    password_hash       VARCHAR(100)             NOT NULL,
    password_changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_password_credentials_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE oauth_identities (
    id             UUID PRIMARY KEY,
    user_id        UUID                     NOT NULL,
    provider       VARCHAR(30)              NOT NULL,
    issuer         VARCHAR(255)             NOT NULL,
    subject        VARCHAR(255)             NOT NULL,
    provider_email VARCHAR(254),
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_oauth_identities_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uq_oauth_identities_provider_issuer_subject UNIQUE (provider, issuer, subject),
    CONSTRAINT uq_oauth_identities_user_provider UNIQUE (user_id, provider)
);

CREATE TABLE auth_sessions (
    id            UUID PRIMARY KEY,
    user_id       UUID                     NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked_at    TIMESTAMP WITH TIME ZONE,
    revoke_reason VARCHAR(50),
    CONSTRAINT fk_auth_sessions_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX ix_auth_sessions_user ON auth_sessions (user_id);

CREATE TABLE refresh_tokens (
    id             UUID PRIMARY KEY,
    session_id     UUID                     NOT NULL,
    token_hash     VARCHAR(64)              NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at    TIMESTAMP WITH TIME ZONE,
    replaced_by_id UUID,
    CONSTRAINT fk_refresh_tokens_session FOREIGN KEY (session_id) REFERENCES auth_sessions (id),
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash)
);

CREATE INDEX ix_refresh_tokens_session ON refresh_tokens (session_id);

CREATE TABLE one_time_tokens (
    id           UUID PRIMARY KEY,
    user_id      UUID                     NOT NULL,
    purpose      VARCHAR(30)              NOT NULL,
    token_hash   VARCHAR(64)              NOT NULL,
    target_email VARCHAR(254),
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at  TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_one_time_tokens_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uq_one_time_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_one_time_tokens_purpose CHECK (purpose IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET'))
);

CREATE INDEX ix_one_time_tokens_user_purpose ON one_time_tokens (user_id, purpose);

-- Khóa theo email đã chuẩn hóa, kể cả email không tồn tại, nên không có FK tới users.
CREATE TABLE login_attempts (
    normalized_email VARCHAR(254) PRIMARY KEY,
    failed_count     INTEGER                  NOT NULL,
    locked_until     TIMESTAMP WITH TIME ZONE,
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL
);
