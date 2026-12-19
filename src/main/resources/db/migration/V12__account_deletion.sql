-- V12: keep deleted emails reserved without storing them

ALTER TABLE users ADD COLUMN deleted_email_hash VARCHAR(64);

CREATE UNIQUE INDEX uq_users_deleted_email_hash
    ON users (deleted_email_hash)
    WHERE deleted_email_hash IS NOT NULL;