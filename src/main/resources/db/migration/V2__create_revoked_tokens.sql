-- V2: Token Blacklist for JWT Logout Revocation & Single-Use Refresh Token Rotation

CREATE TABLE IF NOT EXISTS revoked_tokens (
    id         BIGSERIAL    PRIMARY KEY,
    jti        VARCHAR(64)  NOT NULL UNIQUE,
    username   VARCHAR(150) NOT NULL,
    token_type VARCHAR(20)  NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    revoked_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_revoked_tokens_expires_at
    ON revoked_tokens (expires_at);
