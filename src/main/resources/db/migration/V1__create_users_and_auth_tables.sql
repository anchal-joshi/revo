-- V1: users and authentication-related tables

CREATE TABLE users (
                       id                    UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                       full_name             VARCHAR(120) NOT NULL,
                       email                 VARCHAR(255) NOT NULL,
                       password_hash         VARCHAR(255) NOT NULL,
                       phone                 VARCHAR(30)  NOT NULL,
                       district              VARCHAR(100) NOT NULL,
                       municipality          VARCHAR(120) NOT NULL,
                       bio                   VARCHAR(500),
                       profile_image_url     TEXT,
                       role                  VARCHAR(20)  NOT NULL DEFAULT 'USER',
                       status                VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
                       email_verified        BOOLEAN      NOT NULL DEFAULT FALSE,
                       email_verified_at     TIMESTAMPTZ,
                       deletion_requested_at TIMESTAMPTZ,
                       deleted_at            TIMESTAMPTZ,
                       created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
                       updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),

                       CONSTRAINT uq_users_email UNIQUE (email),
                       CONSTRAINT chk_users_email_lowercase CHECK (email = lower(email)),
                       CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN')),
                       CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'DELETION_PENDING', 'DELETED'))
);

CREATE INDEX idx_users_status_created_at ON users (status, created_at);

CREATE TABLE email_verification_tokens (
                                           id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                                           user_id     UUID         NOT NULL REFERENCES users (id),
                                           token_hash  VARCHAR(255) NOT NULL,
                                           expires_at  TIMESTAMPTZ  NOT NULL,
                                           used_at     TIMESTAMPTZ,
                                           created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),

                                           CONSTRAINT uq_email_verification_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_email_verification_user_expires
    ON email_verification_tokens (user_id, expires_at);

CREATE TABLE refresh_tokens (
                                id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                                user_id     UUID         NOT NULL REFERENCES users (id),
                                token_hash  VARCHAR(255) NOT NULL,
                                expires_at  TIMESTAMPTZ  NOT NULL,
                                revoked_at  TIMESTAMPTZ,
                                created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),

                                CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_tokens_user_revoked_expires
    ON refresh_tokens (user_id, revoked_at, expires_at);