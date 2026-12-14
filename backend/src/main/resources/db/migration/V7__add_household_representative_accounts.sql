ALTER TABLE household_head_term
    ADD CONSTRAINT uq_household_head_term_identity UNIQUE (id, household_id, person_id);

CREATE TABLE resident_account (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    household_id uuid NOT NULL,
    head_term_id uuid NOT NULL,
    representative_person_id uuid NOT NULL,
    email varchar(320) NOT NULL,
    password_hash text,
    status varchar(32) NOT NULL,
    activated_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid NOT NULL,
    CONSTRAINT uq_resident_account_household UNIQUE (household_id),
    CONSTRAINT uq_resident_account_email UNIQUE (email),
    CONSTRAINT fk_resident_account_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_resident_account_head_term
        FOREIGN KEY (head_term_id, household_id, representative_person_id)
        REFERENCES household_head_term (id, household_id, person_id),
    CONSTRAINT fk_resident_account_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_resident_account_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_resident_account_email_normalized
        CHECK (email = lower(btrim(email)) AND email <> ''),
    CONSTRAINT ck_resident_account_status
        CHECK (status IN ('PENDING_ACTIVATION', 'ACTIVE', 'DISABLED')),
    CONSTRAINT ck_resident_account_activation_state CHECK (
        (status = 'PENDING_ACTIVATION' AND password_hash IS NULL AND activated_at IS NULL)
        OR
        (status IN ('ACTIVE', 'DISABLED') AND password_hash IS NOT NULL AND activated_at IS NOT NULL)
    )
);

CREATE INDEX ix_resident_account_household ON resident_account (household_id);
CREATE INDEX ix_resident_account_head_term ON resident_account (head_term_id);
CREATE INDEX ix_resident_account_representative ON resident_account (representative_person_id);
CREATE INDEX ix_resident_account_status ON resident_account (status);

CREATE TABLE resident_account_activation_token (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    resident_account_id uuid NOT NULL,
    token_hash bytea NOT NULL,
    issued_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    invalidated_at timestamptz,
    created_by uuid NOT NULL,
    CONSTRAINT uq_resident_activation_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_resident_activation_token_account
        FOREIGN KEY (resident_account_id) REFERENCES resident_account (id),
    CONSTRAINT fk_resident_activation_token_actor FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT ck_resident_activation_token_expiry
        CHECK (expires_at = issued_at + INTERVAL '24 hours'),
    CONSTRAINT ck_resident_activation_token_resolution
        CHECK (NOT (used_at IS NOT NULL AND invalidated_at IS NOT NULL))
);

CREATE UNIQUE INDEX uq_resident_activation_token_unresolved
    ON resident_account_activation_token (resident_account_id)
    WHERE used_at IS NULL AND invalidated_at IS NULL;
CREATE INDEX ix_resident_activation_token_account ON resident_account_activation_token (resident_account_id);
CREATE INDEX ix_resident_activation_token_expires_at ON resident_account_activation_token (expires_at);

CREATE TABLE resident_refresh_session (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    resident_account_id uuid NOT NULL,
    token_family_id uuid NOT NULL,
    token_hash bytea NOT NULL,
    rotated_from_id uuid,
    issued_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at timestamptz NOT NULL,
    last_used_at timestamptz,
    revoked_at timestamptz,
    revocation_reason varchar(64),
    CONSTRAINT uq_resident_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT uq_resident_refresh_rotated_from UNIQUE (rotated_from_id),
    CONSTRAINT fk_resident_refresh_account FOREIGN KEY (resident_account_id) REFERENCES resident_account (id),
    CONSTRAINT fk_resident_refresh_rotated_from FOREIGN KEY (rotated_from_id) REFERENCES resident_refresh_session (id),
    CONSTRAINT ck_resident_refresh_expiry CHECK (expires_at > issued_at),
    CONSTRAINT ck_resident_refresh_revocation
        CHECK ((revoked_at IS NULL) = (revocation_reason IS NULL)),
    CONSTRAINT ck_resident_refresh_revocation_reason_nonblank
        CHECK (revocation_reason IS NULL OR btrim(revocation_reason) <> '')
);

CREATE INDEX ix_resident_refresh_account_expiry
    ON resident_refresh_session (resident_account_id, expires_at);
CREATE INDEX ix_resident_refresh_token_family ON resident_refresh_session (token_family_id);
CREATE INDEX ix_resident_refresh_active
    ON resident_refresh_session (resident_account_id, expires_at)
    WHERE revoked_at IS NULL;
