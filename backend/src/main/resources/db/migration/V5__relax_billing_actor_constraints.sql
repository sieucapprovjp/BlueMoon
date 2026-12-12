-- E2 billing is writable before A6 authentication supplies account identities.
-- Match the V2/V4 precedent: keep the actor columns nullable and seed no fake account.
ALTER TABLE billing_cycle ALTER COLUMN confirmed_by DROP NOT NULL;
ALTER TABLE mandatory_charge ALTER COLUMN created_by DROP NOT NULL;

-- A voided charge still requires its instant and reason, but A6 must backfill the actor.
ALTER TABLE mandatory_charge DROP CONSTRAINT ck_mandatory_charge_void_state;
ALTER TABLE mandatory_charge ADD CONSTRAINT ck_mandatory_charge_void_state CHECK (
    (lifecycle_status = 'ACTIVE' AND voided_at IS NULL AND voided_by IS NULL AND void_reason IS NULL)
    OR
    (lifecycle_status = 'VOID' AND voided_at IS NOT NULL
        AND void_reason IS NOT NULL AND btrim(void_reason) <> '')
);
