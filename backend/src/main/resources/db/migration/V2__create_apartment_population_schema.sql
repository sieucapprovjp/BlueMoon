CREATE TABLE person (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    full_name text NOT NULL,
    search_name text NOT NULL,
    gender varchar(16),
    phone varchar(32),
    email varchar(320),
    national_id varchar(12),
    archived_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid,
    CONSTRAINT fk_person_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_person_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_person_full_name_nonblank CHECK (btrim(full_name) <> ''),
    CONSTRAINT ck_person_search_name_normalized CHECK (search_name = lower(btrim(search_name)) AND search_name <> ''),
    CONSTRAINT ck_person_gender CHECK (gender IS NULL OR gender IN ('MALE', 'FEMALE', 'OTHER')),
    CONSTRAINT ck_person_phone_nonblank CHECK (phone IS NULL OR btrim(phone) <> ''),
    CONSTRAINT ck_person_email_normalized CHECK (email IS NULL OR (email = lower(btrim(email)) AND email <> '')),
    CONSTRAINT ck_person_national_id CHECK (national_id IS NULL OR national_id ~ '^[0-9]{12}$')
);

CREATE UNIQUE INDEX uq_person_national_id ON person (national_id) WHERE national_id IS NOT NULL;
CREATE INDEX ix_person_email ON person (email);
CREATE INDEX ix_person_phone ON person (phone);
CREATE INDEX ix_person_search_name_trgm ON person USING gin (search_name gin_trgm_ops);
CREATE INDEX ix_person_created_by ON person (created_by);
CREATE INDEX ix_person_updated_by ON person (updated_by);

CREATE TABLE apartment (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    code varchar(32) NOT NULL,
    floor smallint NOT NULL,
    area_square_meters numeric(10,2) NOT NULL,
    retired_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid,
    CONSTRAINT uq_apartment_code UNIQUE (code),
    CONSTRAINT fk_apartment_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_apartment_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_apartment_code_normalized CHECK (code = upper(btrim(code)) AND code <> ''),
    CONSTRAINT ck_apartment_floor CHECK (floor BETWEEN 1 AND 30),
    CONSTRAINT ck_apartment_area CHECK (area_square_meters > 0)
);

CREATE INDEX ix_apartment_floor ON apartment (floor);
CREATE INDEX ix_apartment_created_by ON apartment (created_by);
CREATE INDEX ix_apartment_updated_by ON apartment (updated_by);

CREATE TABLE apartment_ownership (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    apartment_id uuid NOT NULL,
    owner_person_id uuid NOT NULL,
    valid_period daterange NOT NULL,
    change_note text,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    CONSTRAINT fk_apartment_ownership_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_apartment_ownership_owner FOREIGN KEY (owner_person_id) REFERENCES person (id),
    CONSTRAINT fk_apartment_ownership_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT uq_apartment_ownership_apartment_period UNIQUE (apartment_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT uq_apartment_ownership_owner_period UNIQUE (owner_person_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT ck_apartment_ownership_period CHECK (
        NOT isempty(valid_period) AND NOT lower_inf(valid_period) AND lower_inc(valid_period) AND upper_inc(valid_period) IS FALSE
    )
);

CREATE INDEX ix_apartment_ownership_apartment ON apartment_ownership (apartment_id);
CREATE INDEX ix_apartment_ownership_owner ON apartment_ownership (owner_person_id);
CREATE INDEX ix_apartment_ownership_created_by ON apartment_ownership (created_by);

CREATE TABLE household (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    closed_at timestamptz,
    close_reason text,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid,
    CONSTRAINT fk_household_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_household_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_household_close_state CHECK (
        (closed_at IS NULL AND close_reason IS NULL)
        OR (closed_at IS NOT NULL AND close_reason IS NOT NULL AND btrim(close_reason) <> '')
    )
);

CREATE INDEX ix_household_open ON household (id) WHERE closed_at IS NULL;
CREATE INDEX ix_household_created_by ON household (created_by);
CREATE INDEX ix_household_updated_by ON household (updated_by);

CREATE TABLE household_occupancy (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    household_id uuid NOT NULL,
    apartment_id uuid NOT NULL,
    occupancy_type varchar(24) NOT NULL,
    valid_period daterange NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    CONSTRAINT fk_household_occupancy_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_household_occupancy_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_household_occupancy_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT uq_household_occupancy_apartment_period UNIQUE (apartment_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT uq_household_occupancy_household_period UNIQUE (household_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT uq_household_occupancy_household_apartment_period
        UNIQUE (household_id, apartment_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT ck_household_occupancy_type CHECK (occupancy_type IN ('OWNER_OCCUPIED', 'TENANT')),
    CONSTRAINT ck_household_occupancy_period CHECK (
        NOT isempty(valid_period) AND NOT lower_inf(valid_period) AND lower_inc(valid_period) AND upper_inc(valid_period) IS FALSE
    )
);

CREATE INDEX ix_household_occupancy_household ON household_occupancy (household_id);
CREATE INDEX ix_household_occupancy_apartment ON household_occupancy (apartment_id);
CREATE INDEX ix_household_occupancy_created_by ON household_occupancy (created_by);

CREATE TABLE household_membership (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    household_id uuid NOT NULL,
    person_id uuid NOT NULL,
    valid_period daterange NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    CONSTRAINT fk_household_membership_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_household_membership_person FOREIGN KEY (person_id) REFERENCES person (id),
    CONSTRAINT fk_household_membership_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT uq_household_membership_person_period UNIQUE (person_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT uq_household_membership_household_person_period
        UNIQUE (household_id, person_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT ck_household_membership_period CHECK (
        NOT isempty(valid_period) AND NOT lower_inf(valid_period) AND lower_inc(valid_period) AND upper_inc(valid_period) IS FALSE
    )
);

CREATE INDEX ix_household_membership_household ON household_membership (household_id);
CREATE INDEX ix_household_membership_person ON household_membership (person_id);
CREATE INDEX ix_household_membership_created_by ON household_membership (created_by);

CREATE TABLE household_head_term (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    household_id uuid NOT NULL,
    person_id uuid NOT NULL,
    valid_period daterange NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    CONSTRAINT fk_household_head_term_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_household_head_term_person FOREIGN KEY (person_id) REFERENCES person (id),
    CONSTRAINT fk_household_head_term_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_household_head_term_membership
        FOREIGN KEY (household_id, person_id, PERIOD valid_period)
        REFERENCES household_membership (household_id, person_id, PERIOD valid_period),
    CONSTRAINT uq_household_head_term_household_period UNIQUE (household_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT ck_household_head_term_period CHECK (
        NOT isempty(valid_period) AND NOT lower_inf(valid_period) AND lower_inc(valid_period) AND upper_inc(valid_period) IS FALSE
    )
);

CREATE INDEX ix_household_head_term_household ON household_head_term (household_id);
CREATE INDEX ix_household_head_term_person ON household_head_term (person_id);
CREATE INDEX ix_household_head_term_created_by ON household_head_term (created_by);

CREATE TABLE temporary_absence (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    household_id uuid NOT NULL,
    person_id uuid NOT NULL,
    start_date date NOT NULL,
    expected_end_date date NOT NULL,
    actual_end_date date,
    effective_period daterange GENERATED ALWAYS AS (
        daterange(start_date, COALESCE(actual_end_date, expected_end_date), '[)')
    ) STORED NOT NULL,
    destination text NOT NULL,
    reason text NOT NULL,
    status varchar(16) NOT NULL,
    cancelled_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid,
    CONSTRAINT fk_temporary_absence_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_temporary_absence_person FOREIGN KEY (person_id) REFERENCES person (id),
    CONSTRAINT fk_temporary_absence_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_temporary_absence_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT fk_temporary_absence_membership
        FOREIGN KEY (household_id, person_id, PERIOD effective_period)
        REFERENCES household_membership (household_id, person_id, PERIOD valid_period),
    CONSTRAINT ck_temporary_absence_expected_dates CHECK (expected_end_date > start_date),
    CONSTRAINT ck_temporary_absence_actual_dates CHECK (actual_end_date IS NULL OR actual_end_date > start_date),
    CONSTRAINT ck_temporary_absence_destination_nonblank CHECK (btrim(destination) <> ''),
    CONSTRAINT ck_temporary_absence_reason_nonblank CHECK (btrim(reason) <> ''),
    CONSTRAINT ck_temporary_absence_status CHECK (status IN ('REGISTERED', 'ENDED', 'CANCELLED')),
    CONSTRAINT ck_temporary_absence_state CHECK (
        (status = 'REGISTERED' AND actual_end_date IS NULL AND cancelled_at IS NULL)
        OR (status = 'ENDED' AND actual_end_date IS NOT NULL AND cancelled_at IS NULL)
        OR (status = 'CANCELLED' AND actual_end_date IS NULL AND cancelled_at IS NOT NULL)
    ),
    CONSTRAINT ex_temporary_absence_person_period
        EXCLUDE USING gist (person_id WITH =, effective_period WITH &&) WHERE (status <> 'CANCELLED')
);

CREATE INDEX ix_temporary_absence_household ON temporary_absence (household_id);
CREATE INDEX ix_temporary_absence_person ON temporary_absence (person_id);
CREATE INDEX ix_temporary_absence_status ON temporary_absence (status);
CREATE INDEX ix_temporary_absence_effective_period ON temporary_absence USING gist (effective_period);
CREATE INDEX ix_temporary_absence_created_by ON temporary_absence (created_by);
CREATE INDEX ix_temporary_absence_updated_by ON temporary_absence (updated_by);

CREATE TABLE temporary_residence (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    household_id uuid NOT NULL,
    apartment_id uuid NOT NULL,
    person_id uuid NOT NULL,
    start_date date NOT NULL,
    expected_end_date date NOT NULL,
    actual_end_date date,
    effective_period daterange GENERATED ALWAYS AS (
        daterange(start_date, COALESCE(actual_end_date, expected_end_date), '[)')
    ) STORED NOT NULL,
    previous_location text NOT NULL,
    reason text NOT NULL,
    status varchar(16) NOT NULL,
    cancelled_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid,
    CONSTRAINT fk_temporary_residence_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_temporary_residence_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_temporary_residence_person FOREIGN KEY (person_id) REFERENCES person (id),
    CONSTRAINT fk_temporary_residence_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_temporary_residence_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT fk_temporary_residence_occupancy
        FOREIGN KEY (household_id, apartment_id, PERIOD effective_period)
        REFERENCES household_occupancy (household_id, apartment_id, PERIOD valid_period),
    CONSTRAINT ck_temporary_residence_expected_dates CHECK (expected_end_date > start_date),
    CONSTRAINT ck_temporary_residence_actual_dates CHECK (actual_end_date IS NULL OR actual_end_date > start_date),
    CONSTRAINT ck_temporary_residence_previous_location_nonblank CHECK (btrim(previous_location) <> ''),
    CONSTRAINT ck_temporary_residence_reason_nonblank CHECK (btrim(reason) <> ''),
    CONSTRAINT ck_temporary_residence_status CHECK (status IN ('REGISTERED', 'ENDED', 'CANCELLED')),
    CONSTRAINT ck_temporary_residence_state CHECK (
        (status = 'REGISTERED' AND actual_end_date IS NULL AND cancelled_at IS NULL)
        OR (status = 'ENDED' AND actual_end_date IS NOT NULL AND cancelled_at IS NULL)
        OR (status = 'CANCELLED' AND actual_end_date IS NULL AND cancelled_at IS NOT NULL)
    ),
    CONSTRAINT ex_temporary_residence_person_period
        EXCLUDE USING gist (person_id WITH =, effective_period WITH &&) WHERE (status <> 'CANCELLED')
);

CREATE INDEX ix_temporary_residence_household ON temporary_residence (household_id);
CREATE INDEX ix_temporary_residence_apartment ON temporary_residence (apartment_id);
CREATE INDEX ix_temporary_residence_person ON temporary_residence (person_id);
CREATE INDEX ix_temporary_residence_status ON temporary_residence (status);
CREATE INDEX ix_temporary_residence_effective_period ON temporary_residence USING gist (effective_period);
CREATE INDEX ix_temporary_residence_created_by ON temporary_residence (created_by);
CREATE INDEX ix_temporary_residence_updated_by ON temporary_residence (updated_by);
