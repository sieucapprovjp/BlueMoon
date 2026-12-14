-- v2.0 (ADR-017): parking confirmation is recorded on the billing cycle so a retry never picks up
-- registrations added after the first confirmation, even when that month had no billable vehicle.
ALTER TABLE billing_cycle
    ADD COLUMN parking_confirmed_at timestamptz,
    ADD COLUMN parking_confirmed_by uuid,
    ADD CONSTRAINT fk_billing_cycle_parking_confirmed_by FOREIGN KEY (parking_confirmed_by) REFERENCES account (id),
    ADD CONSTRAINT ck_billing_cycle_parking_confirmation CHECK (
        (parking_confirmed_at IS NULL AND parking_confirmed_by IS NULL)
        OR (parking_confirmed_at IS NOT NULL AND parking_confirmed_by IS NOT NULL)
    );

CREATE INDEX ix_billing_cycle_parking_confirmed_by ON billing_cycle (parking_confirmed_by);
