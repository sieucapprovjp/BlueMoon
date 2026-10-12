CREATE EXTENSION IF NOT EXISTS btree_gist;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE account (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    email varchar(320) NOT NULL,
    full_name text NOT NULL,
    phone varchar(32),
    password_hash text,
    role varchar(32) NOT NULL,
    status varchar(32) NOT NULL,
    activated_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid,
    CONSTRAINT uq_account_email UNIQUE (email),
    CONSTRAINT fk_account_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_account_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_account_email_normalized CHECK (email = lower(btrim(email)) AND email <> ''),
    CONSTRAINT ck_account_full_name_nonblank CHECK (btrim(full_name) <> ''),
    CONSTRAINT ck_account_phone_nonblank CHECK (phone IS NULL OR btrim(phone) <> ''),
    CONSTRAINT ck_account_role CHECK (role IN ('ACCOUNT_ADMIN', 'STAFF')),
    CONSTRAINT ck_account_status CHECK (status IN ('PENDING_ACTIVATION', 'ACTIVE', 'DISABLED')),
    CONSTRAINT ck_account_activation_state CHECK (
        (status = 'PENDING_ACTIVATION' AND password_hash IS NULL AND activated_at IS NULL)
        OR
        (status IN ('ACTIVE', 'DISABLED') AND password_hash IS NOT NULL AND activated_at IS NOT NULL)
    )
);

CREATE UNIQUE INDEX uq_account_single_admin ON account (role) WHERE role = 'ACCOUNT_ADMIN';
CREATE INDEX ix_account_status ON account (status);
CREATE INDEX ix_account_role ON account (role);
CREATE INDEX ix_account_created_by ON account (created_by);
CREATE INDEX ix_account_updated_by ON account (updated_by);

CREATE TABLE account_activation_token (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    account_id uuid NOT NULL,
    token_hash bytea NOT NULL,
    issued_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    invalidated_at timestamptz,
    replacement_of_id uuid,
    created_by uuid,
    CONSTRAINT uq_account_activation_token_hash UNIQUE (token_hash),
    CONSTRAINT uq_account_activation_token_replacement UNIQUE (replacement_of_id),
    CONSTRAINT fk_account_activation_token_account FOREIGN KEY (account_id) REFERENCES account (id),
    CONSTRAINT fk_account_activation_token_replacement FOREIGN KEY (replacement_of_id) REFERENCES account_activation_token (id),
    CONSTRAINT fk_account_activation_token_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT ck_account_activation_token_expiry CHECK (expires_at = issued_at + INTERVAL '24 hours'),
    CONSTRAINT ck_account_activation_token_resolution CHECK (NOT (used_at IS NOT NULL AND invalidated_at IS NOT NULL))
);

CREATE UNIQUE INDEX uq_account_activation_token_unresolved
    ON account_activation_token (account_id)
    WHERE used_at IS NULL AND invalidated_at IS NULL;
CREATE INDEX ix_account_activation_token_account ON account_activation_token (account_id);
CREATE INDEX ix_account_activation_token_expires_at ON account_activation_token (expires_at);
CREATE INDEX ix_account_activation_token_created_by ON account_activation_token (created_by);

CREATE TABLE refresh_session (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    account_id uuid NOT NULL,
    token_family_id uuid NOT NULL,
    token_hash bytea NOT NULL,
    rotated_from_id uuid,
    issued_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at timestamptz NOT NULL,
    last_used_at timestamptz,
    revoked_at timestamptz,
    revocation_reason varchar(64),
    CONSTRAINT uq_refresh_session_token_hash UNIQUE (token_hash),
    CONSTRAINT uq_refresh_session_rotated_from UNIQUE (rotated_from_id),
    CONSTRAINT fk_refresh_session_account FOREIGN KEY (account_id) REFERENCES account (id),
    CONSTRAINT fk_refresh_session_rotated_from FOREIGN KEY (rotated_from_id) REFERENCES refresh_session (id),
    CONSTRAINT ck_refresh_session_expiry CHECK (expires_at > issued_at),
    CONSTRAINT ck_refresh_session_revocation CHECK ((revoked_at IS NULL) = (revocation_reason IS NULL)),
    CONSTRAINT ck_refresh_session_revocation_reason_nonblank CHECK (revocation_reason IS NULL OR btrim(revocation_reason) <> '')
);

CREATE INDEX ix_refresh_session_account_expiry ON refresh_session (account_id, expires_at);
CREATE INDEX ix_refresh_session_token_family ON refresh_session (token_family_id);
CREATE INDEX ix_refresh_session_active ON refresh_session (account_id, expires_at) WHERE revoked_at IS NULL;

CREATE TABLE account_status_event (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    account_id uuid NOT NULL,
    from_status varchar(32),
    to_status varchar(32) NOT NULL,
    reason text,
    changed_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    changed_by_account_id uuid,
    CONSTRAINT fk_account_status_event_account FOREIGN KEY (account_id) REFERENCES account (id),
    CONSTRAINT fk_account_status_event_actor FOREIGN KEY (changed_by_account_id) REFERENCES account (id),
    CONSTRAINT ck_account_status_event_from_status CHECK (
        from_status IS NULL OR from_status IN ('PENDING_ACTIVATION', 'ACTIVE', 'DISABLED')
    ),
    CONSTRAINT ck_account_status_event_to_status CHECK (to_status IN ('PENDING_ACTIVATION', 'ACTIVE', 'DISABLED')),
    CONSTRAINT ck_account_status_event_transition CHECK (from_status IS NULL OR from_status <> to_status),
    CONSTRAINT ck_account_status_event_reason CHECK (
        CASE
            WHEN to_status = 'DISABLED' OR from_status = 'DISABLED'
                THEN reason IS NOT NULL AND btrim(reason) <> ''
            ELSE TRUE
        END
    )
);

CREATE INDEX ix_account_status_event_account_changed_at ON account_status_event (account_id, changed_at DESC);
CREATE INDEX ix_account_status_event_actor ON account_status_event (changed_by_account_id);
