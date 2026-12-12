-- E1 fee configuration is writable before A6 authentication supplies account identities.
-- The V2 tables already keep their actor columns nullable for this reason; align these
-- two configuration tables so A6 can populate created_by/updated_by without a fake account.
ALTER TABLE fee_rate ALTER COLUMN created_by DROP NOT NULL;
ALTER TABLE fee_rate ALTER COLUMN updated_by DROP NOT NULL;
ALTER TABLE contribution_campaign ALTER COLUMN created_by DROP NOT NULL;
ALTER TABLE contribution_campaign ALTER COLUMN updated_by DROP NOT NULL;
