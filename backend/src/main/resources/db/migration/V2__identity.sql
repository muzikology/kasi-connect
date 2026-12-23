CREATE TABLE users (
    id           uuid PRIMARY KEY,
    phone        varchar(20) NOT NULL UNIQUE,
    display_name varchar(80),
    created_at   timestamptz NOT NULL,
    updated_at   timestamptz NOT NULL
);

CREATE TABLE user_roles (
    user_id uuid        NOT NULL REFERENCES users ON DELETE CASCADE,
    role    varchar(20) NOT NULL CHECK (role IN ('CUSTOMER', 'OWNER', 'AGENT', 'ADMIN')),
    PRIMARY KEY (user_id, role)
);

CREATE TABLE consents (
    id         uuid PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users ON DELETE CASCADE,
    type       varchar(20) NOT NULL CHECK (type IN ('TERMS', 'PRIVACY', 'MARKETING')),
    version    varchar(30) NOT NULL,
    granted    boolean     NOT NULL,
    created_at timestamptz NOT NULL
);
CREATE INDEX consents_user_idx ON consents (user_id, type, created_at DESC);

CREATE TABLE otp_challenges (
    id          uuid PRIMARY KEY,
    phone       varchar(20)  NOT NULL,
    code_hash   varchar(64)  NOT NULL,
    device_id   varchar(100) NOT NULL,
    ip_hash     varchar(64)  NOT NULL,
    attempts    integer      NOT NULL DEFAULT 0,
    expires_at  timestamptz  NOT NULL,
    consumed_at timestamptz,
    created_at  timestamptz  NOT NULL
);
CREATE INDEX otp_phone_idx ON otp_challenges (phone, created_at DESC);
CREATE INDEX otp_device_idx ON otp_challenges (device_id, created_at);
CREATE INDEX otp_ip_idx ON otp_challenges (ip_hash, created_at);

CREATE TABLE refresh_tokens (
    id         uuid PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users ON DELETE CASCADE,
    family_id  uuid        NOT NULL,
    token_hash varchar(64) NOT NULL UNIQUE,
    mfa        boolean     NOT NULL,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL
);
CREATE INDEX refresh_tokens_family_idx ON refresh_tokens (family_id);
CREATE INDEX refresh_tokens_user_idx ON refresh_tokens (user_id);

CREATE TABLE admin_mfa (
    user_id          uuid PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    secret_encrypted varchar(200) NOT NULL,
    enabled_at       timestamptz,
    last_used_step   bigint       NOT NULL DEFAULT 0,
    failed_attempts  integer      NOT NULL DEFAULT 0,
    locked_until     timestamptz
);

-- No foreign keys: audit history outlives the accounts it refers to.
CREATE TABLE audit_logs (
    id          uuid PRIMARY KEY,
    actor_id    uuid,
    action      varchar(60) NOT NULL,
    target_type varchar(40) NOT NULL,
    target_id   uuid,
    reason      varchar(500),
    created_at  timestamptz NOT NULL
);
CREATE INDEX audit_logs_target_idx ON audit_logs (target_type, target_id);
CREATE INDEX audit_logs_created_idx ON audit_logs (created_at DESC);
