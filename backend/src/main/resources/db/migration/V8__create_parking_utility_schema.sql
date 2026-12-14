-- v2.0 parking and utility charges (ADR-016, ADR-017, ADR-018).
-- Additive: creates six tables and extends payment_allocation. No v1.0 row is changed or removed,
-- and no rate, vehicle, or notice is seeded.

CREATE TABLE vehicle (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    plate_number varchar(32) NOT NULL,
    vehicle_type varchar(16) NOT NULL,
    is_registered boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid NOT NULL,
    CONSTRAINT fk_vehicle_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_vehicle_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_vehicle_plate CHECK (
        plate_number <> '' AND plate_number = upper(plate_number) AND plate_number !~ '\s'
    ),
    CONSTRAINT ck_vehicle_type CHECK (vehicle_type IN ('MOTORCYCLE', 'CAR'))
);

-- A plate may be reused only after its previous registration has ended; the row is kept as history.
CREATE UNIQUE INDEX uq_vehicle_registered_plate ON vehicle (plate_number) WHERE is_registered;
CREATE INDEX ix_vehicle_plate ON vehicle (plate_number);

CREATE INDEX ix_vehicle_type ON vehicle (vehicle_type);
CREATE INDEX ix_vehicle_created_by ON vehicle (created_by);
CREATE INDEX ix_vehicle_updated_by ON vehicle (updated_by);

CREATE TABLE vehicle_registration (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    vehicle_id uuid NOT NULL,
    household_id uuid NOT NULL,
    apartment_id uuid NOT NULL,
    valid_period daterange NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid NOT NULL,
    CONSTRAINT uq_vehicle_registration_vehicle_period UNIQUE (vehicle_id, valid_period WITHOUT OVERLAPS),
    CONSTRAINT fk_vehicle_registration_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicle (id),
    CONSTRAINT fk_vehicle_registration_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_vehicle_registration_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    -- The registration must be fully covered by the household's occupancy of that apartment.
    CONSTRAINT fk_vehicle_registration_occupancy FOREIGN KEY (household_id, apartment_id, PERIOD valid_period)
        REFERENCES household_occupancy (household_id, apartment_id, PERIOD valid_period),
    CONSTRAINT fk_vehicle_registration_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_vehicle_registration_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_vehicle_registration_period CHECK (
        NOT isempty(valid_period) AND NOT lower_inf(valid_period)
        AND lower_inc(valid_period) AND upper_inc(valid_period) IS FALSE
    )
);

CREATE INDEX ix_vehicle_registration_vehicle ON vehicle_registration (vehicle_id);
CREATE INDEX ix_vehicle_registration_household ON vehicle_registration (household_id);
CREATE INDEX ix_vehicle_registration_apartment ON vehicle_registration (apartment_id);
CREATE INDEX ix_vehicle_registration_period ON vehicle_registration USING gist (valid_period);
CREATE INDEX ix_vehicle_registration_created_by ON vehicle_registration (created_by);
CREATE INDEX ix_vehicle_registration_updated_by ON vehicle_registration (updated_by);

CREATE TABLE vehicle_fee_rate (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    fee_code varchar(32) NOT NULL,
    rate_vnd_per_vehicle bigint NOT NULL,
    valid_months daterange NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid NOT NULL,
    CONSTRAINT uq_vehicle_fee_rate_code_months UNIQUE (fee_code, valid_months WITHOUT OVERLAPS),
    CONSTRAINT fk_vehicle_fee_rate_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_vehicle_fee_rate_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_vehicle_fee_rate_code CHECK (fee_code IN ('MOTORCYCLE_PARKING', 'CAR_PARKING')),
    CONSTRAINT ck_vehicle_fee_rate_value CHECK (rate_vnd_per_vehicle > 0),
    CONSTRAINT ck_vehicle_fee_rate_months CHECK (
        NOT isempty(valid_months)
        AND NOT lower_inf(valid_months)
        AND lower_inc(valid_months)
        AND upper_inc(valid_months) IS FALSE
        AND EXTRACT(DAY FROM lower(valid_months)) = 1
        AND (upper_inf(valid_months) OR EXTRACT(DAY FROM upper(valid_months)) = 1)
    )
);

CREATE INDEX ix_vehicle_fee_rate_created_by ON vehicle_fee_rate (created_by);
CREATE INDEX ix_vehicle_fee_rate_updated_by ON vehicle_fee_rate (updated_by);

CREATE TABLE parking_charge (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    billing_cycle_id uuid NOT NULL,
    billing_month date NOT NULL,
    due_date date NOT NULL,
    vehicle_registration_id uuid NOT NULL,
    vehicle_id uuid NOT NULL,
    household_id uuid NOT NULL,
    apartment_id uuid NOT NULL,
    owner_person_id uuid NOT NULL,
    plate_number varchar(32) NOT NULL,
    vehicle_type varchar(16) NOT NULL,
    fee_rate_id uuid NOT NULL,
    fee_code varchar(32) NOT NULL,
    rate_vnd_per_vehicle bigint NOT NULL,
    amount_due bigint NOT NULL,
    lifecycle_status varchar(16) NOT NULL DEFAULT 'ACTIVE',
    replaces_charge_id uuid,
    voided_at timestamptz,
    voided_by uuid,
    void_reason text,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    CONSTRAINT uq_parking_charge_replacement UNIQUE (replaces_charge_id),
    CONSTRAINT fk_parking_charge_cycle FOREIGN KEY (billing_cycle_id) REFERENCES billing_cycle (id),
    CONSTRAINT fk_parking_charge_registration FOREIGN KEY (vehicle_registration_id) REFERENCES vehicle_registration (id),
    CONSTRAINT fk_parking_charge_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicle (id),
    CONSTRAINT fk_parking_charge_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_parking_charge_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_parking_charge_owner FOREIGN KEY (owner_person_id) REFERENCES person (id),
    CONSTRAINT fk_parking_charge_rate FOREIGN KEY (fee_rate_id) REFERENCES vehicle_fee_rate (id),
    CONSTRAINT fk_parking_charge_replaces FOREIGN KEY (replaces_charge_id) REFERENCES parking_charge (id),
    CONSTRAINT fk_parking_charge_voided_by FOREIGN KEY (voided_by) REFERENCES account (id),
    CONSTRAINT fk_parking_charge_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT ck_parking_charge_fee_code CHECK (fee_code IN ('MOTORCYCLE_PARKING', 'CAR_PARKING')),
    CONSTRAINT ck_parking_charge_plate CHECK (plate_number <> ''),
    CONSTRAINT ck_parking_charge_type CHECK (vehicle_type IN ('MOTORCYCLE', 'CAR')),
    CONSTRAINT ck_parking_charge_month CHECK (EXTRACT(DAY FROM billing_month) = 1),
    CONSTRAINT ck_parking_charge_rate CHECK (rate_vnd_per_vehicle > 0),
    CONSTRAINT ck_parking_charge_amount CHECK (amount_due = rate_vnd_per_vehicle),
    CONSTRAINT ck_parking_charge_status CHECK (lifecycle_status IN ('ACTIVE', 'VOID')),
    CONSTRAINT ck_parking_charge_void_state CHECK (
        (lifecycle_status = 'ACTIVE' AND voided_at IS NULL AND voided_by IS NULL AND void_reason IS NULL)
        OR
        (lifecycle_status = 'VOID' AND voided_at IS NOT NULL AND voided_by IS NOT NULL
            AND void_reason IS NOT NULL AND btrim(void_reason) <> '')
    ),
    CONSTRAINT ck_parking_charge_not_self_replacement CHECK (replaces_charge_id IS NULL OR replaces_charge_id <> id)
);

CREATE UNIQUE INDEX uq_parking_charge_active
    ON parking_charge (billing_cycle_id, vehicle_registration_id, fee_code)
    WHERE lifecycle_status = 'ACTIVE';
CREATE INDEX ix_parking_charge_cycle ON parking_charge (billing_cycle_id);
CREATE INDEX ix_parking_charge_registration ON parking_charge (vehicle_registration_id);
CREATE INDEX ix_parking_charge_household ON parking_charge (household_id);
CREATE INDEX ix_parking_charge_apartment ON parking_charge (apartment_id);
CREATE INDEX ix_parking_charge_owner ON parking_charge (owner_person_id);
CREATE INDEX ix_parking_charge_rate ON parking_charge (fee_rate_id);
CREATE INDEX ix_parking_charge_vehicle ON parking_charge (vehicle_id);
CREATE INDEX ix_parking_charge_month ON parking_charge (billing_month);
CREATE INDEX ix_parking_charge_fee_code ON parking_charge (fee_code);
CREATE INDEX ix_parking_charge_lifecycle ON parking_charge (lifecycle_status);
CREATE INDEX ix_parking_charge_voided_by ON parking_charge (voided_by);
CREATE INDEX ix_parking_charge_created_by ON parking_charge (created_by);

CREATE TABLE utility_notice (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    apartment_id uuid NOT NULL,
    utility_type varchar(16) NOT NULL,
    service_month date NOT NULL,
    provider varchar(120) NOT NULL,
    provider_reference varchar(128),
    amount bigint NOT NULL,
    reading_from bigint,
    reading_to bigint,
    lifecycle_status varchar(16) NOT NULL DEFAULT 'ACTIVE',
    replaces_notice_id uuid,
    voided_at timestamptz,
    voided_by uuid,
    void_reason text,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    CONSTRAINT uq_utility_notice_replacement UNIQUE (replaces_notice_id),
    CONSTRAINT fk_utility_notice_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_utility_notice_replaces FOREIGN KEY (replaces_notice_id) REFERENCES utility_notice (id),
    CONSTRAINT fk_utility_notice_voided_by FOREIGN KEY (voided_by) REFERENCES account (id),
    CONSTRAINT fk_utility_notice_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT ck_utility_notice_type CHECK (utility_type IN ('ELECTRICITY', 'WATER', 'INTERNET')),
    CONSTRAINT ck_utility_notice_month CHECK (EXTRACT(DAY FROM service_month) = 1),
    CONSTRAINT ck_utility_notice_provider CHECK (btrim(provider) <> '' AND provider = btrim(provider)),
    CONSTRAINT ck_utility_notice_reference CHECK (provider_reference IS NULL OR (btrim(provider_reference) <> '' AND provider_reference = btrim(provider_reference))),
    CONSTRAINT ck_utility_notice_amount CHECK (amount > 0),
    CONSTRAINT ck_utility_notice_readings CHECK (
        (utility_type = 'INTERNET' AND reading_from IS NULL AND reading_to IS NULL)
        OR (utility_type <> 'INTERNET' AND reading_from IS NOT NULL AND reading_to IS NOT NULL
            AND reading_from >= 0 AND reading_to >= reading_from)
    ),
    CONSTRAINT ck_utility_notice_status CHECK (lifecycle_status IN ('ACTIVE', 'VOID')),
    CONSTRAINT ck_utility_notice_void_state CHECK (
        (lifecycle_status = 'ACTIVE' AND voided_at IS NULL AND voided_by IS NULL AND void_reason IS NULL)
        OR
        (lifecycle_status = 'VOID' AND voided_at IS NOT NULL AND voided_by IS NOT NULL
            AND void_reason IS NOT NULL AND btrim(void_reason) <> '')
    ),
    CONSTRAINT ck_utility_notice_not_self_replacement CHECK (replaces_notice_id IS NULL OR replaces_notice_id <> id)
);

CREATE UNIQUE INDEX uq_utility_notice_active
    ON utility_notice (apartment_id, utility_type, service_month, provider)
    WHERE lifecycle_status = 'ACTIVE';
CREATE INDEX ix_utility_notice_apartment ON utility_notice (apartment_id);
CREATE INDEX ix_utility_notice_month ON utility_notice (service_month);
CREATE INDEX ix_utility_notice_type ON utility_notice (utility_type);
CREATE INDEX ix_utility_notice_lifecycle ON utility_notice (lifecycle_status);
CREATE INDEX ix_utility_notice_voided_by ON utility_notice (voided_by);
CREATE INDEX ix_utility_notice_created_by ON utility_notice (created_by);

CREATE TABLE utility_charge (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    utility_notice_id uuid NOT NULL,
    service_month date NOT NULL,
    apartment_id uuid NOT NULL,
    owner_person_id uuid NOT NULL,
    utility_type varchar(16) NOT NULL,
    provider varchar(120) NOT NULL,
    amount_due bigint NOT NULL,
    lifecycle_status varchar(16) NOT NULL DEFAULT 'ACTIVE',
    replaces_charge_id uuid,
    voided_at timestamptz,
    voided_by uuid,
    void_reason text,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    CONSTRAINT uq_utility_charge_notice UNIQUE (utility_notice_id),
    CONSTRAINT uq_utility_charge_replacement UNIQUE (replaces_charge_id),
    CONSTRAINT fk_utility_charge_replaces FOREIGN KEY (replaces_charge_id) REFERENCES utility_charge (id),
    CONSTRAINT fk_utility_charge_notice FOREIGN KEY (utility_notice_id) REFERENCES utility_notice (id),
    CONSTRAINT fk_utility_charge_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_utility_charge_owner FOREIGN KEY (owner_person_id) REFERENCES person (id),
    CONSTRAINT fk_utility_charge_voided_by FOREIGN KEY (voided_by) REFERENCES account (id),
    CONSTRAINT fk_utility_charge_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT ck_utility_charge_amount CHECK (amount_due > 0),
    CONSTRAINT ck_utility_charge_type CHECK (utility_type IN ('ELECTRICITY', 'WATER', 'INTERNET')),
    CONSTRAINT ck_utility_charge_month CHECK (EXTRACT(DAY FROM service_month) = 1),
    CONSTRAINT ck_utility_charge_not_self_replacement CHECK (replaces_charge_id IS NULL OR replaces_charge_id <> id),
    CONSTRAINT ck_utility_charge_status CHECK (lifecycle_status IN ('ACTIVE', 'VOID')),
    CONSTRAINT ck_utility_charge_void_state CHECK (
        (lifecycle_status = 'ACTIVE' AND voided_at IS NULL AND voided_by IS NULL AND void_reason IS NULL)
        OR
        (lifecycle_status = 'VOID' AND voided_at IS NOT NULL AND voided_by IS NOT NULL
            AND void_reason IS NOT NULL AND btrim(void_reason) <> '')
    )
);

CREATE INDEX ix_utility_charge_apartment ON utility_charge (apartment_id);
CREATE INDEX ix_utility_charge_owner ON utility_charge (owner_person_id);
CREATE INDEX ix_utility_charge_lifecycle ON utility_charge (lifecycle_status);
CREATE INDEX ix_utility_charge_month ON utility_charge (service_month);
CREATE INDEX ix_utility_charge_voided_by ON utility_charge (voided_by);
CREATE INDEX ix_utility_charge_created_by ON utility_charge (created_by);

-- ADR-018: one receipt may settle mandatory, parking, and utility charges. Existing rows keep
-- their mandatory_charge_id and become charge_family = 'MANDATORY' through the column default.
ALTER TABLE payment_allocation
    ADD COLUMN charge_family varchar(16) NOT NULL DEFAULT 'MANDATORY',
    ADD COLUMN parking_charge_id uuid,
    ADD COLUMN utility_charge_id uuid,
    ALTER COLUMN mandatory_charge_id DROP NOT NULL;

ALTER TABLE payment_allocation
    ADD CONSTRAINT fk_payment_allocation_parking_charge
        FOREIGN KEY (parking_charge_id) REFERENCES parking_charge (id),
    ADD CONSTRAINT fk_payment_allocation_utility_charge
        FOREIGN KEY (utility_charge_id) REFERENCES utility_charge (id),
    ADD CONSTRAINT uq_payment_allocation_receipt_parking UNIQUE (payment_receipt_id, parking_charge_id),
    ADD CONSTRAINT uq_payment_allocation_receipt_utility UNIQUE (payment_receipt_id, utility_charge_id),
    ADD CONSTRAINT ck_payment_allocation_family
        CHECK (charge_family IN ('MANDATORY', 'PARKING', 'UTILITY')),
    ADD CONSTRAINT ck_payment_allocation_single_charge CHECK (
        (charge_family = 'MANDATORY' AND mandatory_charge_id IS NOT NULL
            AND parking_charge_id IS NULL AND utility_charge_id IS NULL)
        OR (charge_family = 'PARKING' AND parking_charge_id IS NOT NULL
            AND mandatory_charge_id IS NULL AND utility_charge_id IS NULL)
        OR (charge_family = 'UTILITY' AND utility_charge_id IS NOT NULL
            AND mandatory_charge_id IS NULL AND parking_charge_id IS NULL)
    );

CREATE INDEX ix_payment_allocation_parking_charge
    ON payment_allocation (parking_charge_id) WHERE parking_charge_id IS NOT NULL;
CREATE INDEX ix_payment_allocation_utility_charge
    ON payment_allocation (utility_charge_id) WHERE utility_charge_id IS NOT NULL;
