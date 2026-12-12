-- A mandate created from a public form waits for its customer to confirm the submitted address: the token is stored
-- hashed only (SHA-256 hex), never in plaintext, and the four timestamps are nullable so existing rows are unaffected.
ALTER TABLE T_MANDATE
    ADD COLUMN confirmation_token_hash CHAR(64) DEFAULT NULL,
    ADD COLUMN confirmation_sent_at DATETIME DEFAULT NULL,
    ADD COLUMN confirmation_expires_at DATETIME DEFAULT NULL,
    ADD COLUMN confirmation_confirmed_at DATETIME DEFAULT NULL;

-- A link resolves one mandate at most. MySQL indexes many NULLs, so mandates awaiting no confirmation are unaffected.
CREATE UNIQUE INDEX UK_MANDATE_confirmation_token_hash ON T_MANDATE(confirmation_token_hash);

-- The expiry job selects PENDING_CONFIRMATION mandates by their deadline.
CREATE INDEX I_MANDATE_confirmation_expires_at ON T_MANDATE(status, confirmation_expires_at);

-- The address confirmations shared by a mandate submission and a successful OTP sign-in: global (no tenant_id),
-- hash-only like T_EMAIL_ADDRESS, one row per normalized address, and idempotent.
CREATE TABLE T_CONFIRMED_EMAIL(
    email_hash CHAR(64) NOT NULL,
    confirmed_at DATETIME NOT NULL,
    PRIMARY KEY(email_hash)
) ENGINE = InnoDB;
