-- FR-AUTH-015, ADR-012: single-use, 24-hour password-reset links, kept apart from activation links.
CREATE TABLE account_password_reset_token (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    account_id uuid NOT NULL,
    token_hash bytea NOT NULL,
    issued_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    invalidated_at timestamptz,
    CONSTRAINT uq_account_password_reset_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_account_password_reset_token_account FOREIGN KEY (account_id) REFERENCES account (id),
    CONSTRAINT ck_account_password_reset_token_expiry CHECK (expires_at = issued_at + INTERVAL '24 hours'),
    CONSTRAINT ck_account_password_reset_token_resolution CHECK (NOT (used_at IS NOT NULL AND invalidated_at IS NOT NULL))
);

CREATE UNIQUE INDEX uq_account_password_reset_token_unresolved
    ON account_password_reset_token (account_id)
    WHERE used_at IS NULL AND invalidated_at IS NULL;
CREATE INDEX ix_account_password_reset_token_account ON account_password_reset_token (account_id);
CREATE INDEX ix_account_password_reset_token_expires_at ON account_password_reset_token (expires_at);
