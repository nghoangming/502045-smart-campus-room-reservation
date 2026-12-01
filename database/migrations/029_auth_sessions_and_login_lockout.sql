BEGIN;

CREATE TABLE auth_sessions (
    session_id UUID PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    auth_version INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    idle_expires_at TIMESTAMPTZ NOT NULL,
    absolute_expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT auth_sessions_expiry_order CHECK (idle_expires_at <= absolute_expires_at)
);

CREATE INDEX auth_sessions_user_active_idx
    ON auth_sessions(user_id, absolute_expires_at)
    WHERE revoked_at IS NULL;
CREATE INDEX auth_sessions_expiry_idx ON auth_sessions(absolute_expires_at);

CREATE TABLE auth_refresh_tokens (
    token_hash VARCHAR(64) PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES auth_sessions(session_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT auth_refresh_tokens_hash_format CHECK (token_hash ~ '^[0-9a-f]{64}$')
);

CREATE INDEX auth_refresh_tokens_session_idx ON auth_refresh_tokens(session_id);
CREATE INDEX auth_refresh_tokens_expiry_idx ON auth_refresh_tokens(expires_at);

CREATE TABLE auth_login_attempts (
    identifier_hash VARCHAR(64) PRIMARY KEY,
    failure_count INTEGER NOT NULL DEFAULT 0 CHECK (failure_count >= 0),
    window_started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_until TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT auth_login_attempts_hash_format CHECK (identifier_hash ~ '^[0-9a-f]{64}$')
);

CREATE INDEX auth_login_attempts_cleanup_idx ON auth_login_attempts(updated_at);

CREATE TABLE auth_login_failures (
    failure_id BIGSERIAL PRIMARY KEY,
    identifier_hash VARCHAR(64) NOT NULL,
    failed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT auth_login_failures_hash_format CHECK (identifier_hash ~ '^[0-9a-f]{64}$')
);

CREATE INDEX auth_login_failures_window_idx
    ON auth_login_failures(identifier_hash, failed_at DESC);
CREATE INDEX auth_login_failures_cleanup_idx ON auth_login_failures(failed_at);

COMMIT;
