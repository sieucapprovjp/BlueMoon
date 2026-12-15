-- Local-only, fictional Vietnamese sample data for the database used by the active preview API.
-- Do not run against production or a shared database.
BEGIN;

SELECT pg_advisory_xact_lock(hashtext('bluemoon.preview.sample-data.v1'));

DO $$
BEGIN
  IF current_database() <> 'bluemoon_preview' THEN
    RAISE EXCEPTION 'Refusing to seed a database other than bluemoon_preview';
  END IF;

  IF NOT EXISTS (SELECT 1 FROM account) THEN
    RAISE EXCEPTION 'A local staff account is required for audit references';
  END IF;
END
$$;

CREATE TEMP TABLE seed_actor ON COMMIT DROP AS
SELECT id AS account_id
FROM account
ORDER BY (role = 'ACCOUNT_ADMIN') DESC, created_at
LIMIT 1;

CREATE TEMP TABLE seed_people (
  national_id varchar(12) PRIMARY KEY,
  old_email text,
  full_name text NOT NULL,
  search_name text NOT NULL,
  gender varchar(16) NOT NULL,
  phone varchar(32) NOT NULL,
  email varchar(320) NOT NULL
) ON COMMIT DROP;

INSERT INTO seed_people (national_id, old_email, full_name, search_name, gender, phone, email) VALUES
  ('990000000101', 'resident.ada@bluemoon-demo.example.test', 'Nguyễn Thị Mai Lan', 'nguyen thi mai lan', 'FEMALE', '0900000101', 'nguyen.thi.mai.lan@bluemoon.example.test'),
  ('990000000102', 'resident.alex@bluemoon-demo.example.test', 'Trần Văn Minh', 'tran van minh', 'MALE', '0900000102', 'tran.van.minh@bluemoon.example.test'),
  ('990000000103', 'resident.bao@bluemoon-demo.example.test', 'Lê Hoàng Nam', 'le hoang nam', 'MALE', '0900000103', 'le.hoang.nam@bluemoon.example.test'),
  ('990000000104', 'resident.binh@bluemoon-demo.example.test', 'Phạm Thu Hà', 'pham thu ha', 'FEMALE', '0900000104', 'pham.thu.ha@bluemoon.example.test'),
  ('990000000105', NULL, 'Đỗ Ngọc Linh', 'do ngoc linh', 'FEMALE', '0900000105', 'do.ngoc.linh@bluemoon.example.test');

DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM seed_people s
    JOIN person p ON p.email = s.email OR p.national_id = s.national_id
    WHERE p.national_id IS DISTINCT FROM s.national_id
       OR (p.email IS DISTINCT FROM s.email AND p.email IS DISTINCT FROM s.old_email)
  ) THEN
    RAISE EXCEPTION 'A reserved sample identity conflicts with existing people';
  END IF;
END
$$;

UPDATE person p
SET full_name = s.full_name,
    search_name = s.search_name,
    gender = s.gender,
    phone = s.phone,
    email = s.email,
    updated_at = CURRENT_TIMESTAMP,
    updated_by = (SELECT account_id FROM seed_actor)
FROM seed_people s
WHERE p.national_id = s.national_id
  AND (
    p.full_name IS DISTINCT FROM s.full_name
    OR p.search_name IS DISTINCT FROM s.search_name
    OR p.gender IS DISTINCT FROM s.gender
    OR p.phone IS DISTINCT FROM s.phone
    OR p.email IS DISTINCT FROM s.email
  );

INSERT INTO person (full_name, search_name, gender, phone, email, national_id, created_by, updated_by)
SELECT s.full_name, s.search_name, s.gender, s.phone, s.email, s.national_id,
       a.account_id, a.account_id
FROM seed_people s
CROSS JOIN seed_actor a
WHERE NOT EXISTS (
  SELECT 1 FROM person p WHERE p.national_id = s.national_id
);

CREATE TEMP TABLE seed_apartments (
  old_code varchar(32) NOT NULL,
  new_code varchar(32) PRIMARY KEY,
  floor smallint NOT NULL,
  area_square_meters numeric(10,2) NOT NULL,
  head_email text NOT NULL,
  member_email text NOT NULL
) ON COMMIT DROP;

INSERT INTO seed_apartments (old_code, new_code, floor, area_square_meters, head_email, member_email) VALUES
  ('DEMO-101', 'A1-101', 10, 70.50, 'nguyen.thi.mai.lan@bluemoon.example.test', 'tran.van.minh@bluemoon.example.test'),
  ('DEMO-102', 'A1-102', 10, 82.25, 'le.hoang.nam@bluemoon.example.test', 'pham.thu.ha@bluemoon.example.test');

DO $$
BEGIN
  IF (SELECT count(*) FROM apartment WHERE retired_at IS NULL) <> 2 THEN
    RAISE EXCEPTION 'The preview fixture expects exactly two active apartments; refusing an incomplete billing cycle';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM seed_apartments s
    WHERE (SELECT count(*) FROM apartment a WHERE a.code IN (s.old_code, s.new_code)) <> 1
  ) THEN
    RAISE EXCEPTION 'A sample apartment is missing or its replacement code already exists';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM seed_apartments s
    JOIN apartment a ON a.code IN (s.old_code, s.new_code)
    WHERE a.floor <> s.floor
       OR a.area_square_meters <> s.area_square_meters
       OR a.retired_at IS NOT NULL
  ) THEN
    RAISE EXCEPTION 'A sample apartment code conflicts with existing data';
  END IF;
END
$$;

UPDATE apartment a
SET code = s.new_code,
    updated_at = CURRENT_TIMESTAMP,
    updated_by = (SELECT account_id FROM seed_actor)
FROM seed_apartments s
WHERE a.code = s.old_code;

UPDATE apartment_ownership ownership
SET change_note = 'Thông tin chủ sở hữu ban đầu'
FROM apartment
WHERE apartment.id = ownership.apartment_id
  AND apartment.code IN ('A1-101', 'A1-102')
  AND ownership.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
  AND ownership.change_note IS DISTINCT FROM 'Thông tin chủ sở hữu ban đầu';

CREATE TEMP TABLE seed_households ON COMMIT DROP AS
SELECT
  s.new_code AS apartment_code,
  a.id AS apartment_id,
  ht.household_id,
  head.id AS head_id,
  member.id AS member_id,
  occupancy.id AS occupancy_id
FROM seed_apartments s
JOIN apartment a ON a.code = s.new_code
JOIN person head ON head.email = s.head_email
JOIN person member ON member.email = s.member_email
JOIN household_head_term ht
  ON ht.person_id = head.id
 AND ht.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
JOIN household_membership membership
  ON membership.household_id = ht.household_id
 AND membership.person_id = member.id
 AND membership.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
JOIN household_occupancy occupancy
  ON occupancy.household_id = ht.household_id
 AND occupancy.apartment_id = a.id
 AND occupancy.occupancy_type = 'OWNER_OCCUPIED'
 AND occupancy.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
JOIN apartment_ownership ownership
  ON ownership.apartment_id = a.id
 AND ownership.owner_person_id = head.id
 AND ownership.valid_period @> DATE '2027-01-01';

DO $$
BEGIN
  IF (SELECT count(*) FROM seed_households) <> 2 THEN
    RAISE EXCEPTION 'Could not resolve both current sample households and their January owners';
  END IF;
END
$$;

UPDATE temporary_absence t
SET household_id = h.household_id,
    person_id = h.member_id,
    expected_end_date = DATE '2026-12-12',
    actual_end_date = DATE '2026-12-10',
    destination = 'Thành phố Đà Nẵng',
    reason = 'Thăm gia đình',
    status = 'ENDED',
    updated_at = CURRENT_TIMESTAMP,
    updated_by = actor.account_id
FROM seed_households h
CROSS JOIN seed_actor actor
WHERE h.apartment_code = 'A1-101'
  AND t.person_id = h.member_id
  AND t.start_date = DATE '2026-12-03'
  AND (
    t.household_id IS DISTINCT FROM h.household_id
    OR t.expected_end_date IS DISTINCT FROM DATE '2026-12-12'
    OR t.actual_end_date IS DISTINCT FROM DATE '2026-12-10'
    OR t.destination IS DISTINCT FROM 'Thành phố Đà Nẵng'
    OR t.reason IS DISTINCT FROM 'Thăm gia đình'
    OR t.status IS DISTINCT FROM 'ENDED'
  );

INSERT INTO temporary_absence (
  household_id, person_id, start_date, expected_end_date, actual_end_date,
  destination, reason, status, created_by, updated_by
)
SELECT h.household_id, h.member_id, DATE '2026-12-03', DATE '2026-12-12', DATE '2026-12-10',
       'Thành phố Đà Nẵng', 'Thăm gia đình', 'ENDED', a.account_id, a.account_id
FROM seed_households h
CROSS JOIN seed_actor a
WHERE h.apartment_code = 'A1-101'
  AND NOT EXISTS (
    SELECT 1 FROM temporary_absence t
    WHERE t.household_id = h.household_id
      AND t.person_id = h.member_id
      AND t.start_date = DATE '2026-12-03'
  );

UPDATE temporary_residence t
SET household_id = h.household_id,
    apartment_id = h.apartment_id,
    person_id = p.id,
    expected_end_date = DATE '2026-12-25',
    actual_end_date = NULL,
    previous_location = 'Thành phố Hải Phòng',
    reason = 'Thăm người thân',
    status = 'REGISTERED',
    updated_at = CURRENT_TIMESTAMP,
    updated_by = actor.account_id
FROM seed_households h
JOIN person p ON p.email = 'do.ngoc.linh@bluemoon.example.test'
CROSS JOIN seed_actor actor
WHERE h.apartment_code = 'A1-102'
  AND t.person_id = p.id
  AND t.start_date = DATE '2026-12-05'
  AND (
    t.household_id IS DISTINCT FROM h.household_id
    OR t.apartment_id IS DISTINCT FROM h.apartment_id
    OR t.expected_end_date IS DISTINCT FROM DATE '2026-12-25'
    OR t.actual_end_date IS NOT NULL
    OR t.previous_location IS DISTINCT FROM 'Thành phố Hải Phòng'
    OR t.reason IS DISTINCT FROM 'Thăm người thân'
    OR t.status IS DISTINCT FROM 'REGISTERED'
  );

INSERT INTO temporary_residence (
  household_id, apartment_id, person_id, start_date, expected_end_date,
  previous_location, reason, status, created_by, updated_by
)
SELECT h.household_id, h.apartment_id, p.id, DATE '2026-12-05', DATE '2026-12-25',
       'Thành phố Hải Phòng', 'Thăm người thân', 'REGISTERED', a.account_id, a.account_id
FROM seed_households h
JOIN person p ON p.email = 'do.ngoc.linh@bluemoon.example.test'
CROSS JOIN seed_actor a
WHERE h.apartment_code = 'A1-102'
  AND NOT EXISTS (
    SELECT 1 FROM temporary_residence t
    WHERE t.person_id = p.id
      AND t.household_id = h.household_id
      AND t.start_date = DATE '2026-12-05'
  );

INSERT INTO fee_rate (fee_code, rate_vnd_per_square_meter, valid_months, created_by, updated_by)
SELECT rates.fee_code, rates.rate_vnd_per_square_meter,
       daterange(DATE '2027-01-01', NULL, '[)'), a.account_id, a.account_id
FROM (VALUES
  ('SERVICE_FEE', 5000::bigint),
  ('MANAGEMENT_FEE', 7000::bigint)
) AS rates(fee_code, rate_vnd_per_square_meter)
CROSS JOIN seed_actor a
WHERE NOT EXISTS (
  SELECT 1 FROM fee_rate r
  WHERE r.fee_code = rates.fee_code
    AND r.valid_months = daterange(DATE '2027-01-01', NULL, '[)')
);

DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM billing_cycle
    WHERE billing_month = DATE '2027-01-01'
      AND due_date <> DATE '2027-01-31'
  ) THEN
    RAISE EXCEPTION 'The January 2027 billing cycle already exists with a different due date';
  END IF;
END
$$;

INSERT INTO billing_cycle (billing_month, due_date, confirmed_by)
SELECT DATE '2027-01-01', DATE '2027-01-31', a.account_id
FROM seed_actor a
WHERE NOT EXISTS (
  SELECT 1 FROM billing_cycle WHERE billing_month = DATE '2027-01-01'
);

INSERT INTO mandatory_charge (
  billing_cycle_id, apartment_id, owner_person_id, fee_rate_id, fee_code,
  area_square_meters, rate_vnd_per_square_meter, amount_due, lifecycle_status, created_by
)
SELECT cycle.id, h.apartment_id, ownership.owner_person_id, rate.id, rate.fee_code,
       apartment.area_square_meters, rate.rate_vnd_per_square_meter,
       round(apartment.area_square_meters * rate.rate_vnd_per_square_meter)::bigint,
       'ACTIVE', actor.account_id
FROM seed_households h
JOIN apartment ON apartment.id = h.apartment_id
JOIN apartment_ownership ownership
  ON ownership.apartment_id = apartment.id
 AND ownership.valid_period @> DATE '2027-01-01'
JOIN billing_cycle cycle ON cycle.billing_month = DATE '2027-01-01'
JOIN fee_rate rate ON rate.valid_months @> cycle.billing_month
CROSS JOIN seed_actor actor
WHERE NOT EXISTS (
  SELECT 1 FROM mandatory_charge charge
  WHERE charge.billing_cycle_id = cycle.id
    AND charge.apartment_id = apartment.id
    AND charge.fee_code = rate.fee_code
    AND charge.lifecycle_status = 'ACTIVE'
);

UPDATE contribution_campaign campaign
SET name = 'Quỹ sách cộng đồng BlueMoon',
    description = 'Góp sách và kinh phí xây dựng tủ sách chung cho cư dân.',
    updated_at = CURRENT_TIMESTAMP,
    updated_by = actor.account_id
FROM seed_actor actor
WHERE campaign.start_date = DATE '2026-12-01'
  AND campaign.end_date = DATE '2027-01-31'
  AND campaign.target_amount = 5000000
  AND campaign.suggested_amount = 100000
  AND campaign.created_by = actor.account_id
  AND campaign.name ILIKE '%BlueMoon%'
  AND (
    campaign.name IS DISTINCT FROM 'Quỹ sách cộng đồng BlueMoon'
    OR campaign.description IS DISTINCT FROM 'Góp sách và kinh phí xây dựng tủ sách chung cho cư dân.'
  );

INSERT INTO contribution_campaign (
  name, description, start_date, end_date, target_amount, suggested_amount,
  status, created_by, updated_by
)
SELECT 'Quỹ sách cộng đồng BlueMoon',
       'Góp sách và kinh phí xây dựng tủ sách chung cho cư dân.',
       DATE '2026-12-01', DATE '2027-01-31', 5000000, 100000,
       'ACTIVE', a.account_id, a.account_id
FROM seed_actor a
WHERE NOT EXISTS (
  SELECT 1 FROM contribution_campaign
  WHERE name = 'Quỹ sách cộng đồng BlueMoon'
    AND start_date = DATE '2026-12-01'
    AND end_date = DATE '2027-01-31'
);

DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM contribution_receipt receipt
    JOIN (VALUES
      ('A1-101', 150000::bigint, TIMESTAMPTZ '2026-12-10 10:30:00+07', 'BANK_TRANSFER', 'CT-20261210-101'),
      ('A1-102', 200000::bigint, TIMESTAMPTZ '2026-12-12 11:15:00+07', 'CASH', 'CT-20261212-102')
    ) AS expected(apartment_code, amount, paid_at, payment_method, payment_reference)
      ON receipt.payment_reference = expected.payment_reference
    JOIN seed_households h ON h.apartment_code = expected.apartment_code
    JOIN contribution_campaign campaign
      ON campaign.name = 'Quỹ sách cộng đồng BlueMoon'
     AND campaign.start_date = DATE '2026-12-01'
     AND campaign.end_date = DATE '2027-01-31'
    WHERE receipt.contribution_campaign_id <> campaign.id
       OR receipt.household_occupancy_id <> h.occupancy_id
       OR receipt.amount <> expected.amount
       OR receipt.paid_at <> expected.paid_at
       OR receipt.payment_method <> expected.payment_method
       OR receipt.payer_person_id <> h.head_id
  ) THEN
    RAISE EXCEPTION 'A contribution receipt reference conflicts with the sample fixture';
  END IF;
END
$$;

UPDATE contribution_receipt receipt
SET payer_name = person.full_name,
    payer_person_id = person.id,
    note = contributions.note,
    collected_by = actor.account_id
FROM (VALUES
  ('A1-101', 'CT-20261210-101', 'Ủng hộ quỹ sách cộng đồng'),
  ('A1-102', 'CT-20261212-102', 'Ủng hộ quỹ sách cộng đồng')
) AS contributions(apartment_code, payment_reference, note)
JOIN seed_households h ON h.apartment_code = contributions.apartment_code
JOIN person ON person.id = h.head_id
CROSS JOIN seed_actor actor
WHERE receipt.payment_reference = contributions.payment_reference
  AND (
    receipt.payer_name IS DISTINCT FROM person.full_name
    OR receipt.note IS DISTINCT FROM contributions.note
    OR receipt.payer_person_id IS DISTINCT FROM person.id
    OR receipt.collected_by IS DISTINCT FROM actor.account_id
  );

INSERT INTO contribution_receipt (
  contribution_campaign_id, household_occupancy_id, amount, paid_at,
  payment_method, payment_reference, payer_name, payer_person_id,
  collected_by, note
)
SELECT campaign.id, h.occupancy_id, contributions.amount, contributions.paid_at,
       contributions.payment_method, contributions.payment_reference,
       person.full_name, person.id, actor.account_id, contributions.note
FROM (VALUES
  ('A1-101', 150000::bigint, TIMESTAMPTZ '2026-12-10 10:30:00+07', 'BANK_TRANSFER', 'CT-20261210-101', 'Ủng hộ quỹ sách cộng đồng'),
  ('A1-102', 200000::bigint, TIMESTAMPTZ '2026-12-12 11:15:00+07', 'CASH', 'CT-20261212-102', 'Ủng hộ quỹ sách cộng đồng')
) AS contributions(apartment_code, amount, paid_at, payment_method, payment_reference, note)
JOIN seed_households h ON h.apartment_code = contributions.apartment_code
JOIN person ON person.id = h.head_id
JOIN contribution_campaign campaign
  ON campaign.name = 'Quỹ sách cộng đồng BlueMoon'
 AND campaign.start_date = DATE '2026-12-01'
 AND campaign.end_date = DATE '2027-01-31'
CROSS JOIN seed_actor actor
WHERE NOT EXISTS (
  SELECT 1 FROM contribution_receipt receipt
  WHERE receipt.payment_reference = contributions.payment_reference
);

CREATE TEMP TABLE seed_utility_data (
  apartment_code varchar(32) NOT NULL,
  utility_type varchar(16) NOT NULL,
  provider varchar(120) NOT NULL,
  provider_reference varchar(128) NOT NULL,
  amount bigint NOT NULL,
  reading_from bigint,
  reading_to bigint,
  PRIMARY KEY (apartment_code, utility_type)
) ON COMMIT DROP;

INSERT INTO seed_utility_data (
  apartment_code, utility_type, provider, provider_reference, amount, reading_from, reading_to
) VALUES
  ('A1-101', 'ELECTRICITY', 'Điện lực Ánh Dương', 'AD-202612-A101-E', 875000, 1520, 1764),
  ('A1-101', 'WATER', 'Nước sạch Minh Tâm', 'MT-202612-A101-W', 195000, 740, 755),
  ('A1-101', 'INTERNET', 'Mạng Sao Mai', 'SM-202612-A101-I', 220000, NULL, NULL),
  ('A1-102', 'ELECTRICITY', 'Điện lực Ánh Dương', 'AD-202612-A102-E', 857500, 840, 1075),
  ('A1-102', 'WATER', 'Nước sạch Minh Tâm', 'MT-202612-A102-W', 225000, 512, 529),
  ('A1-102', 'INTERNET', 'Mạng Sao Mai', 'SM-202612-A102-I', 220000, NULL, NULL);

CREATE TEMP TABLE seed_utilities ON COMMIT DROP AS
SELECT data.*, apartment.id AS apartment_id, ownership.owner_person_id
FROM seed_utility_data data
JOIN apartment ON apartment.code = data.apartment_code
JOIN apartment_ownership ownership
  ON ownership.apartment_id = apartment.id
 AND ownership.valid_period @> DATE '2026-12-01';

DO $$
BEGIN
  IF (SELECT count(*) FROM seed_utilities) <> 6 THEN
    RAISE EXCEPTION 'Could not resolve an owner for every December utility notice';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM seed_utilities s
    JOIN utility_notice notice
      ON notice.apartment_id = s.apartment_id
     AND notice.utility_type = s.utility_type
     AND notice.service_month = DATE '2026-12-01'
     AND notice.provider_reference = s.provider_reference
    WHERE notice.lifecycle_status <> 'ACTIVE'
       OR notice.provider_reference IS DISTINCT FROM s.provider_reference
       OR notice.amount <> s.amount
       OR notice.reading_from IS DISTINCT FROM s.reading_from
       OR notice.reading_to IS DISTINCT FROM s.reading_to
  ) THEN
    RAISE EXCEPTION 'A December utility notice conflicts with the sample fixture';
  END IF;
END
$$;

UPDATE utility_notice notice
SET provider = s.provider
FROM seed_utilities s
WHERE notice.apartment_id = s.apartment_id
  AND notice.utility_type = s.utility_type
  AND notice.service_month = DATE '2026-12-01'
  AND notice.provider_reference = s.provider_reference
  AND notice.lifecycle_status = 'ACTIVE'
  AND notice.provider IS DISTINCT FROM s.provider;

INSERT INTO utility_notice (
  apartment_id, utility_type, service_month, provider, provider_reference,
  amount, reading_from, reading_to, lifecycle_status, created_by
)
SELECT s.apartment_id, s.utility_type, DATE '2026-12-01', s.provider, s.provider_reference,
       s.amount, s.reading_from, s.reading_to, 'ACTIVE', a.account_id
FROM seed_utilities s
CROSS JOIN seed_actor a
WHERE NOT EXISTS (
  SELECT 1 FROM utility_notice notice
  WHERE notice.apartment_id = s.apartment_id
    AND notice.utility_type = s.utility_type
    AND notice.service_month = DATE '2026-12-01'
    AND notice.provider = s.provider
);

INSERT INTO utility_charge (
  utility_notice_id, service_month, apartment_id, owner_person_id,
  utility_type, provider, amount_due, created_by
)
SELECT notice.id, notice.service_month, notice.apartment_id, s.owner_person_id,
       notice.utility_type, notice.provider, notice.amount, actor.account_id
FROM seed_utilities s
JOIN utility_notice notice
  ON notice.apartment_id = s.apartment_id
 AND notice.utility_type = s.utility_type
 AND notice.service_month = DATE '2026-12-01'
 AND notice.provider = s.provider
CROSS JOIN seed_actor actor
WHERE notice.lifecycle_status = 'ACTIVE'
  AND NOT EXISTS (
    SELECT 1 FROM utility_charge charge WHERE charge.utility_notice_id = notice.id
  );

UPDATE utility_charge charge
SET provider = notice.provider
FROM utility_notice notice
JOIN seed_utilities s
  ON s.apartment_id = notice.apartment_id
 AND s.utility_type = notice.utility_type
 AND s.provider_reference = notice.provider_reference
WHERE charge.utility_notice_id = notice.id
  AND charge.provider IS DISTINCT FROM notice.provider;

CREATE TEMP TABLE seed_payments (
  apartment_code varchar(32) NOT NULL,
  total_amount bigint NOT NULL,
  paid_at timestamptz NOT NULL,
  payment_method varchar(24) NOT NULL,
  payment_reference varchar(128) PRIMARY KEY,
  note text NOT NULL
) ON COMMIT DROP;

INSERT INTO seed_payments (apartment_code, total_amount, paid_at, payment_method, payment_reference, note) VALUES
  ('A1-101', 1070000, TIMESTAMPTZ '2026-12-10 10:30:00+07', 'BANK_TRANSFER', 'NH-20261210-101', 'Thanh toán tiền điện và nước tháng 12/2026'),
  ('A1-102', 857500, TIMESTAMPTZ '2026-12-12 11:15:00+07', 'BANK_TRANSFER', 'NH-20261212-102', 'Thanh toán tiền điện tháng 12/2026');

DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM seed_payments s
    JOIN payment_receipt receipt ON receipt.payment_reference = s.payment_reference
    JOIN seed_households h ON h.apartment_code = s.apartment_code
    WHERE receipt.total_amount <> s.total_amount
       OR receipt.paid_at <> s.paid_at
       OR receipt.payment_method <> s.payment_method
       OR receipt.payer_person_id <> h.head_id
  ) THEN
    RAISE EXCEPTION 'A payment receipt reference conflicts with the sample fixture';
  END IF;
END
$$;

UPDATE payment_receipt receipt
SET payer_name = person.full_name,
    payer_person_id = person.id,
    note = s.note,
    collected_by = actor.account_id
FROM seed_payments s
JOIN seed_households h ON h.apartment_code = s.apartment_code
JOIN person ON person.id = h.head_id
CROSS JOIN seed_actor actor
WHERE receipt.payment_reference = s.payment_reference
  AND (
    receipt.payer_name IS DISTINCT FROM person.full_name
    OR receipt.payer_person_id IS DISTINCT FROM person.id
    OR receipt.note IS DISTINCT FROM s.note
    OR receipt.collected_by IS DISTINCT FROM actor.account_id
  );

INSERT INTO payment_receipt (
  total_amount, paid_at, payment_method, payment_reference,
  payer_name, payer_person_id, collected_by, note
)
SELECT s.total_amount, s.paid_at, s.payment_method, s.payment_reference,
       person.full_name, person.id, actor.account_id, s.note
FROM seed_payments s
JOIN seed_households h ON h.apartment_code = s.apartment_code
JOIN person ON person.id = h.head_id
CROSS JOIN seed_actor actor
WHERE NOT EXISTS (
  SELECT 1 FROM payment_receipt receipt
  WHERE receipt.payment_reference = s.payment_reference
);

CREATE TEMP TABLE seed_payment_allocations (
  payment_reference varchar(128) NOT NULL,
  apartment_code varchar(32) NOT NULL,
  utility_type varchar(16) NOT NULL,
  amount bigint NOT NULL,
  PRIMARY KEY (payment_reference, apartment_code, utility_type)
) ON COMMIT DROP;

INSERT INTO seed_payment_allocations (payment_reference, apartment_code, utility_type, amount) VALUES
  ('NH-20261210-101', 'A1-101', 'ELECTRICITY', 875000),
  ('NH-20261210-101', 'A1-101', 'WATER', 195000),
  ('NH-20261212-102', 'A1-102', 'ELECTRICITY', 857500);

INSERT INTO payment_allocation (
  payment_receipt_id, charge_family, utility_charge_id, amount
)
SELECT receipt.id, 'UTILITY', charge.id, allocation.amount
FROM seed_payment_allocations allocation
JOIN payment_receipt receipt
  ON receipt.payment_reference = allocation.payment_reference
JOIN apartment ON apartment.code = allocation.apartment_code
JOIN utility_notice notice
  ON notice.apartment_id = apartment.id
 AND notice.utility_type = allocation.utility_type
 AND notice.service_month = DATE '2026-12-01'
 AND notice.lifecycle_status = 'ACTIVE'
JOIN utility_charge charge
  ON charge.utility_notice_id = notice.id
 AND charge.lifecycle_status = 'ACTIVE'
WHERE NOT EXISTS (
  SELECT 1 FROM payment_allocation existing
  WHERE existing.payment_receipt_id = receipt.id
    AND existing.utility_charge_id = charge.id
);

INSERT INTO vehicle (plate_number, vehicle_type, is_registered, created_by, updated_by)
SELECT vehicles.plate_number, vehicles.vehicle_type, true, actor.account_id, actor.account_id
FROM (VALUES
  ('30B1-000.01', 'MOTORCYCLE', 'A1-101'),
  ('30B1-000.02', 'MOTORCYCLE', 'A1-102'),
  ('30A-000.03', 'CAR', 'A1-102')
) AS vehicles(plate_number, vehicle_type, apartment_code)
CROSS JOIN seed_actor actor
WHERE NOT EXISTS (
  SELECT 1 FROM vehicle v WHERE v.plate_number = vehicles.plate_number
);

DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM (VALUES
      ('30B1-000.01', 'MOTORCYCLE'),
      ('30B1-000.02', 'MOTORCYCLE'),
      ('30A-000.03', 'CAR')
    ) AS expected(plate_number, vehicle_type)
    JOIN vehicle v USING (plate_number)
    WHERE v.vehicle_type <> expected.vehicle_type OR NOT v.is_registered
  ) THEN
    RAISE EXCEPTION 'A vehicle plate conflicts with the sample fixture';
  END IF;
END
$$;

INSERT INTO vehicle_registration (
  vehicle_id, household_id, apartment_id, valid_period, created_by, updated_by
)
SELECT vehicle.id, household.household_id, household.apartment_id,
       daterange(DATE '2026-11-01', NULL, '[)'), actor.account_id, actor.account_id
FROM (VALUES
  ('30B1-000.01', 'A1-101'),
  ('30B1-000.02', 'A1-102'),
  ('30A-000.03', 'A1-102')
) AS expected(plate_number, apartment_code)
JOIN vehicle ON vehicle.plate_number = expected.plate_number
JOIN seed_households household ON household.apartment_code = expected.apartment_code
CROSS JOIN seed_actor actor
WHERE NOT EXISTS (
  SELECT 1 FROM vehicle_registration registration
  WHERE registration.vehicle_id = vehicle.id
    AND registration.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
);

INSERT INTO vehicle_fee_rate (fee_code, rate_vnd_per_vehicle, valid_months, created_by, updated_by)
SELECT rates.fee_code, rates.rate_vnd_per_vehicle,
       daterange(DATE '2027-01-01', NULL, '[)'), actor.account_id, actor.account_id
FROM (VALUES
  ('MOTORCYCLE_PARKING', 70000::bigint),
  ('CAR_PARKING', 1200000::bigint)
) AS rates(fee_code, rate_vnd_per_vehicle)
CROSS JOIN seed_actor actor
WHERE NOT EXISTS (
  SELECT 1 FROM vehicle_fee_rate rate
  WHERE rate.fee_code = rates.fee_code
    AND rate.valid_months = daterange(DATE '2027-01-01', NULL, '[)')
);

INSERT INTO parking_charge (
  billing_cycle_id, billing_month, due_date, vehicle_registration_id, vehicle_id,
  household_id, apartment_id, owner_person_id, plate_number, vehicle_type,
  fee_rate_id, fee_code, rate_vnd_per_vehicle, amount_due, created_by
)
SELECT cycle.id, cycle.billing_month, cycle.due_date, registration.id, vehicle.id,
       registration.household_id, registration.apartment_id, ownership.owner_person_id,
       vehicle.plate_number, vehicle.vehicle_type, rate.id, rate.fee_code,
       rate.rate_vnd_per_vehicle, rate.rate_vnd_per_vehicle, actor.account_id
FROM billing_cycle cycle
JOIN vehicle_registration registration ON registration.valid_period @> cycle.billing_month
JOIN vehicle ON vehicle.id = registration.vehicle_id
JOIN apartment_ownership ownership
  ON ownership.apartment_id = registration.apartment_id
 AND ownership.valid_period @> cycle.billing_month
JOIN vehicle_fee_rate rate
  ON rate.fee_code = CASE vehicle.vehicle_type
       WHEN 'MOTORCYCLE' THEN 'MOTORCYCLE_PARKING'
       WHEN 'CAR' THEN 'CAR_PARKING'
     END
 AND rate.valid_months @> cycle.billing_month
CROSS JOIN seed_actor actor
WHERE cycle.billing_month = DATE '2027-01-01'
  AND NOT EXISTS (
    SELECT 1 FROM parking_charge charge
    WHERE charge.billing_cycle_id = cycle.id
      AND charge.vehicle_registration_id = registration.id
      AND charge.fee_code = rate.fee_code
      AND charge.lifecycle_status = 'ACTIVE'
  );

UPDATE billing_cycle
SET parking_confirmed_at = COALESCE(parking_confirmed_at, CURRENT_TIMESTAMP),
    parking_confirmed_by = COALESCE(parking_confirmed_by, (SELECT account_id FROM seed_actor))
WHERE billing_month = DATE '2027-01-01';

DO $$
BEGIN
  IF (SELECT count(*) FROM apartment WHERE code IN ('A1-101', 'A1-102')) <> 2
     OR (SELECT count(*) FROM person WHERE national_id IN (
       '990000000101', '990000000102', '990000000103', '990000000104', '990000000105'
     )) <> 5
     OR (SELECT count(*) FROM temporary_absence t
         JOIN person p ON p.id = t.person_id
         WHERE p.national_id = '990000000102'
           AND t.start_date = DATE '2026-12-03'
           AND t.actual_end_date = DATE '2026-12-10'
           AND t.status = 'ENDED') <> 1
     OR (SELECT count(*) FROM temporary_residence t
         JOIN person p ON p.id = t.person_id
         WHERE p.national_id = '990000000105'
           AND t.start_date = DATE '2026-12-05'
           AND t.expected_end_date = DATE '2026-12-25'
           AND t.status = 'REGISTERED') <> 1
     OR (SELECT count(*) FROM fee_rate
         WHERE valid_months = daterange(DATE '2027-01-01', NULL, '[)')) <> 2
     OR (SELECT count(*) FROM billing_cycle
         WHERE billing_month = DATE '2027-01-01'
           AND due_date = DATE '2027-01-31'
           AND parking_confirmed_at IS NOT NULL
           AND parking_confirmed_by IS NOT NULL) <> 1
     OR (SELECT count(*) FROM mandatory_charge charge
         JOIN billing_cycle cycle ON cycle.id = charge.billing_cycle_id
         WHERE cycle.billing_month = DATE '2027-01-01'
           AND charge.lifecycle_status = 'ACTIVE') <> 4
     OR (SELECT count(*) FROM payment_receipt
         WHERE payment_reference IN ('NH-20261210-101', 'NH-20261212-102')) <> 2
     OR (SELECT count(*) FROM payment_allocation allocation
         JOIN payment_receipt receipt ON receipt.id = allocation.payment_receipt_id
         WHERE receipt.payment_reference IN ('NH-20261210-101', 'NH-20261212-102')
           AND allocation.charge_family = 'UTILITY'
           AND allocation.utility_charge_id IS NOT NULL) <> 3
     OR (SELECT count(*) FROM contribution_campaign
         WHERE name = 'Quỹ sách cộng đồng BlueMoon'
           AND status = 'ACTIVE') <> 1
     OR (SELECT count(*) FROM contribution_receipt
         WHERE payment_reference IN ('CT-20261210-101', 'CT-20261212-102')) <> 2
     OR (SELECT count(*) FROM vehicle
         WHERE plate_number IN ('30B1-000.01', '30B1-000.02', '30A-000.03')
           AND is_registered) <> 3
     OR (SELECT count(*) FROM vehicle_registration registration
         JOIN vehicle ON vehicle.id = registration.vehicle_id
         WHERE vehicle.plate_number IN ('30B1-000.01', '30B1-000.02', '30A-000.03')
           AND registration.valid_period = daterange(DATE '2026-11-01', NULL, '[)')) <> 3
     OR (SELECT count(*) FROM vehicle_fee_rate
         WHERE valid_months = daterange(DATE '2027-01-01', NULL, '[)')) <> 2
     OR (SELECT count(*) FROM parking_charge charge
         JOIN billing_cycle cycle ON cycle.id = charge.billing_cycle_id
         WHERE cycle.billing_month = DATE '2027-01-01'
           AND charge.lifecycle_status = 'ACTIVE') <> 3
     OR (SELECT count(*) FROM utility_notice
         WHERE service_month = DATE '2026-12-01'
           AND lifecycle_status = 'ACTIVE'
           AND provider_reference IN (
             'AD-202612-A101-E', 'MT-202612-A101-W', 'SM-202612-A101-I',
             'AD-202612-A102-E', 'MT-202612-A102-W', 'SM-202612-A102-I'
           )) <> 6
     OR (SELECT count(*) FROM utility_charge charge
         JOIN utility_notice notice ON notice.id = charge.utility_notice_id
         WHERE notice.service_month = DATE '2026-12-01'
           AND notice.provider_reference IN (
             'AD-202612-A101-E', 'MT-202612-A101-W', 'SM-202612-A101-I',
             'AD-202612-A102-E', 'MT-202612-A102-W', 'SM-202612-A102-I'
           )
           AND charge.amount_due = notice.amount) <> 6
     OR EXISTS (SELECT 1 FROM apartment WHERE code ILIKE '%DEMO%')
     OR EXISTS (SELECT 1 FROM person WHERE full_name ILIKE '%DEMO%' OR email ILIKE '%DEMO%')
     OR EXISTS (
       SELECT 1 FROM person
       WHERE national_id IN ('990000000101', '990000000102', '990000000103', '990000000104', '990000000105')
         AND full_name LIKE '%?%'
     )
     OR EXISTS (
       SELECT 1 FROM apartment_ownership ownership
       JOIN apartment ON apartment.id = ownership.apartment_id
       WHERE apartment.code IN ('A1-101', 'A1-102')
         AND ownership.change_note ILIKE '%demo%'
     )
     OR EXISTS (
       SELECT 1 FROM apartment_ownership ownership
       JOIN apartment ON apartment.id = ownership.apartment_id
       WHERE apartment.code IN ('A1-101', 'A1-102')
         AND ownership.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
         AND ownership.change_note LIKE '%?%'
     )
     OR EXISTS (
       SELECT 1 FROM temporary_absence t
       JOIN person p ON p.id = t.person_id
       WHERE p.national_id = '990000000102'
         AND t.start_date = DATE '2026-12-03'
         AND (t.destination LIKE '%?%' OR t.reason LIKE '%?%')
     )
     OR EXISTS (
       SELECT 1 FROM temporary_residence t
       JOIN person p ON p.id = t.person_id
       WHERE p.national_id = '990000000105'
         AND t.start_date = DATE '2026-12-05'
         AND (t.previous_location LIKE '%?%' OR t.reason LIKE '%?%')
     )
     OR EXISTS (
       SELECT 1 FROM contribution_campaign
       WHERE start_date = DATE '2026-12-01'
         AND end_date = DATE '2027-01-31'
         AND (name LIKE '%?%' OR description LIKE '%?%' OR name ILIKE '%DEMO%' OR description ILIKE '%DEMO%')
     )
     OR EXISTS (
       SELECT 1 FROM contribution_receipt
       WHERE payment_reference IN ('CT-20261210-101', 'CT-20261212-102')
         AND (payer_name LIKE '%?%' OR note LIKE '%?%' OR payer_name ILIKE '%DEMO%' OR note ILIKE '%DEMO%')
     )
     OR EXISTS (
       SELECT 1 FROM utility_notice
       WHERE provider_reference IN (
         'AD-202612-A101-E', 'MT-202612-A101-W', 'SM-202612-A101-I',
         'AD-202612-A102-E', 'MT-202612-A102-W', 'SM-202612-A102-I'
       )
         AND (provider LIKE '%?%' OR provider ILIKE '%DEMO%')
     )
     OR EXISTS (
       SELECT 1
       FROM utility_charge charge
       JOIN utility_notice notice ON notice.id = charge.utility_notice_id
       WHERE notice.provider_reference IN (
         'AD-202612-A101-E', 'MT-202612-A101-W', 'SM-202612-A101-I',
         'AD-202612-A102-E', 'MT-202612-A102-W', 'SM-202612-A102-I'
       )
         AND (charge.provider LIKE '%?%' OR charge.provider ILIKE '%DEMO%')
     )
     OR EXISTS (
       SELECT 1 FROM payment_receipt
       WHERE payment_reference IN ('NH-20261210-101', 'NH-20261212-102')
         AND (payer_name LIKE '%?%' OR note LIKE '%?%' OR payer_name ILIKE '%DEMO%' OR note ILIKE '%DEMO%')
     )
  THEN
    RAISE EXCEPTION 'Preview sample data verification failed; transaction will roll back';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM payment_receipt receipt
    JOIN payment_allocation allocation ON allocation.payment_receipt_id = receipt.id
    WHERE receipt.payment_reference IN ('NH-20261210-101', 'NH-20261212-102')
    GROUP BY receipt.id, receipt.total_amount
    HAVING sum(allocation.amount) <> receipt.total_amount
  ) THEN
    RAISE EXCEPTION 'A sample payment receipt does not balance to its allocations';
  END IF;
END
$$;

COMMIT;

SELECT
  (SELECT count(*) FROM apartment WHERE code IN ('A1-101', 'A1-102')) AS apartments,
  (SELECT count(*) FROM person WHERE national_id IN (
    '990000000101', '990000000102', '990000000103', '990000000104', '990000000105'
  )) AS people,
  (SELECT count(*) FROM temporary_absence WHERE start_date = DATE '2026-12-03') AS temporary_absences,
  (SELECT count(*) FROM temporary_residence WHERE start_date = DATE '2026-12-05') AS temporary_residences,
  (SELECT count(*) FROM billing_cycle WHERE billing_month = DATE '2027-01-01') AS billing_cycles,
  (SELECT count(*) FROM mandatory_charge charge
   JOIN billing_cycle cycle ON cycle.id = charge.billing_cycle_id
   WHERE cycle.billing_month = DATE '2027-01-01' AND charge.lifecycle_status = 'ACTIVE') AS mandatory_charges,
  (SELECT count(*) FROM payment_receipt WHERE payment_reference IN ('NH-20261210-101', 'NH-20261212-102')) AS payment_receipts,
  (SELECT count(*) FROM contribution_campaign WHERE name = 'Quỹ sách cộng đồng BlueMoon') AS campaigns,
  (SELECT count(*) FROM contribution_receipt WHERE payment_reference IN ('CT-20261210-101', 'CT-20261212-102')) AS contribution_receipts,
  (SELECT count(*) FROM vehicle WHERE plate_number IN ('30B1-000.01', '30B1-000.02', '30A-000.03')) AS vehicles,
  (SELECT count(*) FROM parking_charge charge
   JOIN billing_cycle cycle ON cycle.id = charge.billing_cycle_id
   WHERE cycle.billing_month = DATE '2027-01-01' AND charge.lifecycle_status = 'ACTIVE') AS parking_charges,
  (SELECT count(*) FROM utility_notice
   WHERE provider_reference IN (
     'AD-202612-A101-E', 'MT-202612-A101-W', 'SM-202612-A101-I',
     'AD-202612-A102-E', 'MT-202612-A102-W', 'SM-202612-A102-I'
   )) AS utility_notices,
  (SELECT count(*) FROM utility_charge charge
   JOIN utility_notice notice ON notice.id = charge.utility_notice_id
   WHERE notice.provider_reference IN (
     'AD-202612-A101-E', 'MT-202612-A101-W', 'SM-202612-A101-I',
     'AD-202612-A102-E', 'MT-202612-A102-W', 'SM-202612-A102-I'
   )) AS utility_charges;
