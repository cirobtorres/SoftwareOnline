-- Phase 1: admin users (no public sign-up; admins are invited or bootstrapped).
CREATE TABLE users (
    id                  UUID                        NOT NULL,
    -- Always stored normalized (trim + lower case)
    email               VARCHAR(254)                NOT NULL,
    -- BCrypt. NULL = no usable password yet (invited, not accepted)
    password_hash       VARCHAR(100),
    role                VARCHAR(20)                 NOT NULL,
    enabled             BOOLEAN                     NOT NULL DEFAULT TRUE,
    email_verified_at   TIMESTAMP(6) WITH TIME ZONE,
    failed_attempts     INTEGER                     NOT NULL DEFAULT 0,
    locked_until        TIMESTAMP(6) WITH TIME ZONE,
    last_login_at       TIMESTAMP(6) WITH TIME ZONE,
    -- Access tokens with iat before this instant are rejected (password change, sign out everywhere, disable)
    tokens_valid_after  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    created_at          TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP(6) WITH TIME ZONE NOT NULL,

    CONSTRAINT pk_users PRIMARY KEY (id),
    -- The unique constraint already creates the index on email
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_email_normalized CHECK (email = lower(btrim(email))),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN')),
    CONSTRAINT ck_users_failed_attempts CHECK (failed_attempts >= 0)
);
