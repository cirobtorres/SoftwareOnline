-- Phase 1: opaque refresh tokens (only the SHA-256 is stored), rotated inside a family.
-- Revoked tokens are kept until they expire: reuse detection needs them.
CREATE TABLE refresh_tokens (
    id           UUID                        NOT NULL,
    family_id    UUID                        NOT NULL,
    user_id      UUID                        NOT NULL,
    token_hash   VARCHAR(64)                 NOT NULL,
    created_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    revoked_at   TIMESTAMP(6) WITH TIME ZONE,
    replaced_by  UUID,
    user_agent   VARCHAR(512),
    ip           VARCHAR(45),

    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    -- The cleanup job may delete the successor first (they expire independently)
    CONSTRAINT fk_refresh_tokens_replaced_by FOREIGN KEY (replaced_by) REFERENCES refresh_tokens (id) ON DELETE SET NULL
);

CREATE INDEX ix_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX ix_refresh_tokens_family_id ON refresh_tokens (family_id);
CREATE INDEX ix_refresh_tokens_expires_at ON refresh_tokens (expires_at);
