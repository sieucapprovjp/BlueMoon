CREATE SEQUENCE payment_receipt_number_seq AS bigint START WITH 1 INCREMENT BY 1 MAXVALUE 9999999999 NO CYCLE;
CREATE SEQUENCE contribution_receipt_number_seq AS bigint START WITH 1 INCREMENT BY 1 MAXVALUE 9999999999 NO CYCLE;

CREATE TABLE fee_rate (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    fee_code varchar(32) NOT NULL,
    rate_vnd_per_square_meter bigint NOT NULL,
    valid_months daterange NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid NOT NULL,
    CONSTRAINT fk_fee_rate_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_fee_rate_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT uq_fee_rate_code_months UNIQUE (fee_code, valid_months WITHOUT OVERLAPS),
    CONSTRAINT ck_fee_rate_code CHECK (fee_code IN ('SERVICE_FEE', 'MANAGEMENT_FEE')),
    CONSTRAINT ck_fee_rate_value CHECK (
        (fee_code = 'SERVICE_FEE' AND rate_vnd_per_square_meter BETWEEN 2500 AND 16500)
        OR (fee_code = 'MANAGEMENT_FEE' AND rate_vnd_per_square_meter >= 7000)
    ),
    CONSTRAINT ck_fee_rate_months CHECK (
        NOT isempty(valid_months)
        AND NOT lower_inf(valid_months)
        AND lower_inc(valid_months)
        AND upper_inc(valid_months) IS FALSE
        AND EXTRACT(DAY FROM lower(valid_months)) = 1
        AND (upper_inf(valid_months) OR EXTRACT(DAY FROM upper(valid_months)) = 1)
    )
);

CREATE INDEX ix_fee_rate_created_by ON fee_rate (created_by);
CREATE INDEX ix_fee_rate_updated_by ON fee_rate (updated_by);

CREATE TABLE billing_cycle (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    billing_month date NOT NULL,
    due_date date NOT NULL,
    confirmed_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmed_by uuid NOT NULL,
    CONSTRAINT uq_billing_cycle_month UNIQUE (billing_month),
    CONSTRAINT fk_billing_cycle_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES account (id),
    CONSTRAINT ck_billing_cycle_month CHECK (EXTRACT(DAY FROM billing_month) = 1),
    CONSTRAINT ck_billing_cycle_due_date CHECK (due_date >= billing_month)
);

CREATE INDEX ix_billing_cycle_due_date ON billing_cycle (due_date);
CREATE INDEX ix_billing_cycle_confirmed_by ON billing_cycle (confirmed_by);

CREATE TABLE mandatory_charge (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    billing_cycle_id uuid NOT NULL,
    apartment_id uuid NOT NULL,
    owner_person_id uuid NOT NULL,
    fee_rate_id uuid NOT NULL,
    fee_code varchar(32) NOT NULL,
    area_square_meters numeric(10,2) NOT NULL,
    rate_vnd_per_square_meter bigint NOT NULL,
    amount_due bigint NOT NULL,
    lifecycle_status varchar(16) NOT NULL DEFAULT 'ACTIVE',
    replaces_charge_id uuid,
    voided_at timestamptz,
    voided_by uuid,
    void_reason text,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    CONSTRAINT uq_mandatory_charge_replacement UNIQUE (replaces_charge_id),
    CONSTRAINT fk_mandatory_charge_cycle FOREIGN KEY (billing_cycle_id) REFERENCES billing_cycle (id),
    CONSTRAINT fk_mandatory_charge_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_mandatory_charge_owner FOREIGN KEY (owner_person_id) REFERENCES person (id),
    CONSTRAINT fk_mandatory_charge_rate FOREIGN KEY (fee_rate_id) REFERENCES fee_rate (id),
    CONSTRAINT fk_mandatory_charge_replaces FOREIGN KEY (replaces_charge_id) REFERENCES mandatory_charge (id),
    CONSTRAINT fk_mandatory_charge_voided_by FOREIGN KEY (voided_by) REFERENCES account (id),
    CONSTRAINT fk_mandatory_charge_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT ck_mandatory_charge_fee_code CHECK (fee_code IN ('SERVICE_FEE', 'MANAGEMENT_FEE')),
    CONSTRAINT ck_mandatory_charge_area CHECK (area_square_meters > 0),
    CONSTRAINT ck_mandatory_charge_rate CHECK (rate_vnd_per_square_meter > 0),
    CONSTRAINT ck_mandatory_charge_amount CHECK (amount_due > 0),
    CONSTRAINT ck_mandatory_charge_status CHECK (lifecycle_status IN ('ACTIVE', 'VOID')),
    CONSTRAINT ck_mandatory_charge_void_state CHECK (
        (lifecycle_status = 'ACTIVE' AND voided_at IS NULL AND voided_by IS NULL AND void_reason IS NULL)
        OR
        (lifecycle_status = 'VOID' AND voided_at IS NOT NULL AND voided_by IS NOT NULL
            AND void_reason IS NOT NULL AND btrim(void_reason) <> '')
    ),
    CONSTRAINT ck_mandatory_charge_not_self_replacement CHECK (replaces_charge_id IS NULL OR replaces_charge_id <> id)
);

CREATE UNIQUE INDEX uq_mandatory_charge_active
    ON mandatory_charge (billing_cycle_id, apartment_id, fee_code)
    WHERE lifecycle_status = 'ACTIVE';
CREATE INDEX ix_mandatory_charge_cycle ON mandatory_charge (billing_cycle_id);
CREATE INDEX ix_mandatory_charge_apartment ON mandatory_charge (apartment_id);
CREATE INDEX ix_mandatory_charge_owner ON mandatory_charge (owner_person_id);
CREATE INDEX ix_mandatory_charge_rate_id ON mandatory_charge (fee_rate_id);
CREATE INDEX ix_mandatory_charge_fee_code ON mandatory_charge (fee_code);
CREATE INDEX ix_mandatory_charge_lifecycle ON mandatory_charge (lifecycle_status);
CREATE INDEX ix_mandatory_charge_voided_by ON mandatory_charge (voided_by);
CREATE INDEX ix_mandatory_charge_created_by ON mandatory_charge (created_by);

CREATE TABLE payment_receipt (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    receipt_number varchar(32) NOT NULL DEFAULT ('PAY-' || lpad(nextval('payment_receipt_number_seq')::text, 10, '0')),
    total_amount bigint NOT NULL,
    paid_at timestamptz NOT NULL,
    payment_method varchar(24) NOT NULL,
    payment_reference varchar(128),
    payer_name text NOT NULL,
    payer_person_id uuid,
    collected_by uuid NOT NULL,
    note text,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_payment_receipt_number UNIQUE (receipt_number),
    CONSTRAINT fk_payment_receipt_payer FOREIGN KEY (payer_person_id) REFERENCES person (id),
    CONSTRAINT fk_payment_receipt_collected_by FOREIGN KEY (collected_by) REFERENCES account (id),
    CONSTRAINT ck_payment_receipt_number CHECK (receipt_number ~ '^PAY-[0-9]{10}$'),
    CONSTRAINT ck_payment_receipt_amount CHECK (total_amount > 0),
    CONSTRAINT ck_payment_receipt_method CHECK (payment_method IN ('CASH', 'BANK_TRANSFER')),
    CONSTRAINT ck_payment_receipt_reference_nonblank CHECK (payment_reference IS NULL OR btrim(payment_reference) <> ''),
    CONSTRAINT ck_payment_receipt_payer_name_nonblank CHECK (btrim(payer_name) <> '')
);

CREATE INDEX ix_payment_receipt_paid_at ON payment_receipt (paid_at);
CREATE INDEX ix_payment_receipt_payer ON payment_receipt (payer_person_id);
CREATE INDEX ix_payment_receipt_collector ON payment_receipt (collected_by);
CREATE INDEX ix_payment_receipt_method ON payment_receipt (payment_method);

CREATE TABLE payment_allocation (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    payment_receipt_id uuid NOT NULL,
    mandatory_charge_id uuid NOT NULL,
    amount bigint NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_payment_allocation_receipt_charge UNIQUE (payment_receipt_id, mandatory_charge_id),
    CONSTRAINT fk_payment_allocation_receipt FOREIGN KEY (payment_receipt_id) REFERENCES payment_receipt (id),
    CONSTRAINT fk_payment_allocation_charge FOREIGN KEY (mandatory_charge_id) REFERENCES mandatory_charge (id),
    CONSTRAINT ck_payment_allocation_amount CHECK (amount > 0)
);

CREATE INDEX ix_payment_allocation_receipt ON payment_allocation (payment_receipt_id);
CREATE INDEX ix_payment_allocation_charge ON payment_allocation (mandatory_charge_id);

CREATE TABLE payment_receipt_reversal (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    payment_receipt_id uuid NOT NULL,
    reason text NOT NULL,
    reversed_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reversed_by uuid NOT NULL,
    CONSTRAINT uq_payment_receipt_reversal_receipt UNIQUE (payment_receipt_id),
    CONSTRAINT fk_payment_receipt_reversal_receipt FOREIGN KEY (payment_receipt_id) REFERENCES payment_receipt (id),
    CONSTRAINT fk_payment_receipt_reversal_actor FOREIGN KEY (reversed_by) REFERENCES account (id),
    CONSTRAINT ck_payment_receipt_reversal_reason CHECK (btrim(reason) <> '')
);

CREATE INDEX ix_payment_receipt_reversal_actor ON payment_receipt_reversal (reversed_by);

CREATE TABLE contribution_campaign (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    name text NOT NULL,
    description text,
    start_date date NOT NULL,
    end_date date NOT NULL,
    target_amount bigint,
    suggested_amount bigint,
    status varchar(16) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by uuid NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by uuid NOT NULL,
    CONSTRAINT fk_contribution_campaign_created_by FOREIGN KEY (created_by) REFERENCES account (id),
    CONSTRAINT fk_contribution_campaign_updated_by FOREIGN KEY (updated_by) REFERENCES account (id),
    CONSTRAINT ck_contribution_campaign_name CHECK (btrim(name) <> ''),
    CONSTRAINT ck_contribution_campaign_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_contribution_campaign_target CHECK (target_amount IS NULL OR target_amount > 0),
    CONSTRAINT ck_contribution_campaign_suggestion CHECK (suggested_amount IS NULL OR suggested_amount > 0),
    CONSTRAINT ck_contribution_campaign_status CHECK (status IN ('DRAFT', 'ACTIVE', 'CLOSED', 'CANCELLED'))
);

CREATE INDEX ix_contribution_campaign_status ON contribution_campaign (status);
CREATE INDEX ix_contribution_campaign_dates ON contribution_campaign (start_date, end_date);
CREATE INDEX ix_contribution_campaign_created_by ON contribution_campaign (created_by);
CREATE INDEX ix_contribution_campaign_updated_by ON contribution_campaign (updated_by);

CREATE TABLE contribution_receipt (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    receipt_number varchar(32) NOT NULL DEFAULT ('CON-' || lpad(nextval('contribution_receipt_number_seq')::text, 10, '0')),
    contribution_campaign_id uuid NOT NULL,
    household_occupancy_id uuid NOT NULL,
    amount bigint NOT NULL,
    paid_at timestamptz NOT NULL,
    payment_method varchar(24) NOT NULL,
    payment_reference varchar(128),
    payer_name text NOT NULL,
    payer_person_id uuid,
    collected_by uuid NOT NULL,
    note text,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_contribution_receipt_number UNIQUE (receipt_number),
    CONSTRAINT fk_contribution_receipt_campaign FOREIGN KEY (contribution_campaign_id) REFERENCES contribution_campaign (id),
    CONSTRAINT fk_contribution_receipt_occupancy FOREIGN KEY (household_occupancy_id) REFERENCES household_occupancy (id),
    CONSTRAINT fk_contribution_receipt_payer FOREIGN KEY (payer_person_id) REFERENCES person (id),
    CONSTRAINT fk_contribution_receipt_collected_by FOREIGN KEY (collected_by) REFERENCES account (id),
    CONSTRAINT ck_contribution_receipt_number CHECK (receipt_number ~ '^CON-[0-9]{10}$'),
    CONSTRAINT ck_contribution_receipt_amount CHECK (amount > 0),
    CONSTRAINT ck_contribution_receipt_method CHECK (payment_method IN ('CASH', 'BANK_TRANSFER')),
    CONSTRAINT ck_contribution_receipt_reference_nonblank CHECK (payment_reference IS NULL OR btrim(payment_reference) <> ''),
    CONSTRAINT ck_contribution_receipt_payer_name_nonblank CHECK (btrim(payer_name) <> '')
);

CREATE INDEX ix_contribution_receipt_campaign ON contribution_receipt (contribution_campaign_id);
CREATE INDEX ix_contribution_receipt_occupancy ON contribution_receipt (household_occupancy_id);
CREATE INDEX ix_contribution_receipt_paid_at ON contribution_receipt (paid_at);
CREATE INDEX ix_contribution_receipt_payer ON contribution_receipt (payer_person_id);
CREATE INDEX ix_contribution_receipt_collector ON contribution_receipt (collected_by);

CREATE TABLE contribution_receipt_reversal (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    contribution_receipt_id uuid NOT NULL,
    reason text NOT NULL,
    reversed_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reversed_by uuid NOT NULL,
    CONSTRAINT uq_contribution_receipt_reversal_receipt UNIQUE (contribution_receipt_id),
    CONSTRAINT fk_contribution_receipt_reversal_receipt FOREIGN KEY (contribution_receipt_id) REFERENCES contribution_receipt (id),
    CONSTRAINT fk_contribution_receipt_reversal_actor FOREIGN KEY (reversed_by) REFERENCES account (id),
    CONSTRAINT ck_contribution_receipt_reversal_reason CHECK (btrim(reason) <> '')
);

CREATE INDEX ix_contribution_receipt_reversal_actor ON contribution_receipt_reversal (reversed_by);
