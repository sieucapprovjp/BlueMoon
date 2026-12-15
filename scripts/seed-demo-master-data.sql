BEGIN;

SELECT pg_advisory_xact_lock(hashtext('bluemoon.local-demo.master-data.v1'));

DO $$
BEGIN
  IF current_database() <> 'bluemoon' THEN
    RAISE EXCEPTION 'Refusing to seed a database other than bluemoon';
  END IF;
END
$$;

CREATE TEMP TABLE demo_people (
  full_name text NOT NULL,
  email text NOT NULL,
  national_id varchar(12) NOT NULL,
  gender varchar(16) NOT NULL,
  phone varchar(32) NOT NULL
) ON COMMIT DROP;

INSERT INTO demo_people (full_name, email, national_id, gender, phone) VALUES
  ('Demo Resident Ada North', 'resident.ada@bluemoon-demo.example.test', '990000000101', 'FEMALE', '0900000101'),
  ('Demo Resident Alex North', 'resident.alex@bluemoon-demo.example.test', '990000000102', 'MALE', '0900000102'),
  ('Demo Resident Bao East', 'resident.bao@bluemoon-demo.example.test', '990000000103', 'MALE', '0900000103'),
  ('Demo Resident Binh East', 'resident.binh@bluemoon-demo.example.test', '990000000104', 'OTHER', '0900000104');

CREATE TEMP TABLE demo_homes (
  code varchar(32) NOT NULL,
  floor smallint NOT NULL,
  area_square_meters numeric(10,2) NOT NULL,
  head_email text NOT NULL,
  member_email text NOT NULL
) ON COMMIT DROP;

INSERT INTO demo_homes (code, floor, area_square_meters, head_email, member_email) VALUES
  ('DEMO-101', 10, 70.50, 'resident.ada@bluemoon-demo.example.test', 'resident.alex@bluemoon-demo.example.test'),
  ('DEMO-102', 10, 82.25, 'resident.bao@bluemoon-demo.example.test', 'resident.binh@bluemoon-demo.example.test');

DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM apartment a
    JOIN demo_homes d USING (code)
    WHERE a.floor <> d.floor
       OR a.area_square_meters <> d.area_square_meters
       OR a.retired_at IS NOT NULL
  ) THEN
    RAISE EXCEPTION 'A reserved demo apartment code conflicts with existing data';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM demo_people d
    JOIN person p ON p.email = d.email OR p.national_id = d.national_id
    WHERE p.full_name IS DISTINCT FROM d.full_name
       OR p.email IS DISTINCT FROM d.email
       OR p.national_id IS DISTINCT FROM d.national_id
       OR p.gender IS DISTINCT FROM d.gender
       OR p.phone IS DISTINCT FROM d.phone
       OR p.archived_at IS NOT NULL
  ) THEN
    RAISE EXCEPTION 'A reserved demo identity conflicts with existing data';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM demo_people d
    WHERE (SELECT count(*) FROM person p WHERE p.email = d.email OR p.national_id = d.national_id) > 1
  ) THEN
    RAISE EXCEPTION 'A reserved demo identity matches multiple existing people';
  END IF;
END
$$;

INSERT INTO person (full_name, search_name, gender, phone, email, national_id)
SELECT d.full_name, lower(btrim(d.full_name)), d.gender, d.phone, d.email, d.national_id
FROM demo_people d
WHERE NOT EXISTS (
  SELECT 1 FROM person p WHERE p.email = d.email AND p.national_id = d.national_id
);

INSERT INTO apartment (code, floor, area_square_meters)
SELECT d.code, d.floor, d.area_square_meters
FROM demo_homes d
WHERE NOT EXISTS (SELECT 1 FROM apartment a WHERE a.code = d.code);

CREATE TEMP TABLE demo_households ON COMMIT DROP AS
SELECT
  d.code,
  a.id AS apartment_id,
  head.id AS head_id,
  member.id AS member_id,
  COALESCE(
    (
      SELECT ht.household_id
      FROM household_head_term ht
      WHERE ht.person_id = head.id
        AND ht.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
    ),
    uuidv7()
  ) AS household_id
FROM demo_homes d
JOIN apartment a ON a.code = d.code
JOIN person head ON head.email = d.head_email
JOIN person member ON member.email = d.member_email;

DO $$
DECLARE
  demo_period daterange := daterange(DATE '2026-11-01', NULL, '[)');
BEGIN
  IF (SELECT count(*) FROM demo_households) <> 2 THEN
    RAISE EXCEPTION 'Could not resolve the two demo apartments and households';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM household_membership m
    JOIN demo_households d ON m.person_id IN (d.head_id, d.member_id)
    WHERE m.valid_period && demo_period
      AND NOT (
        m.household_id = d.household_id
        AND m.valid_period = demo_period
      )
  ) THEN
    RAISE EXCEPTION 'A demo resident already has a conflicting household membership';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM household_head_term ht
    JOIN demo_households d ON ht.person_id = d.head_id
    WHERE ht.valid_period && demo_period
      AND NOT (
        ht.household_id = d.household_id
        AND ht.valid_period = demo_period
      )
  ) THEN
    RAISE EXCEPTION 'A demo household head already has a conflicting head term';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM apartment_ownership o
    JOIN demo_households d ON o.apartment_id = d.apartment_id
    WHERE o.valid_period && demo_period
      AND NOT (
        o.owner_person_id = d.head_id
        AND o.valid_period = demo_period
      )
  ) THEN
    RAISE EXCEPTION 'A demo apartment already has conflicting ownership';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM household_occupancy o
    JOIN demo_households d ON o.apartment_id = d.apartment_id
    WHERE o.valid_period && demo_period
      AND NOT (
        o.household_id = d.household_id
        AND o.occupancy_type = 'OWNER_OCCUPIED'
        AND o.valid_period = demo_period
      )
  ) THEN
    RAISE EXCEPTION 'A demo apartment already has conflicting occupancy';
  END IF;
END
$$;

INSERT INTO household (id)
SELECT d.household_id
FROM demo_households d
WHERE NOT EXISTS (SELECT 1 FROM household h WHERE h.id = d.household_id);

INSERT INTO household_membership (household_id, person_id, valid_period)
SELECT d.household_id, members.person_id, daterange(DATE '2026-11-01', NULL, '[)')
FROM demo_households d
CROSS JOIN LATERAL (
  SELECT d.head_id AS person_id
  UNION ALL
  SELECT d.member_id
) members
WHERE NOT EXISTS (
  SELECT 1
  FROM household_membership m
  WHERE m.household_id = d.household_id
    AND m.person_id = members.person_id
    AND m.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
);

INSERT INTO household_head_term (household_id, person_id, valid_period)
SELECT d.household_id, d.head_id, daterange(DATE '2026-11-01', NULL, '[)')
FROM demo_households d
WHERE NOT EXISTS (
  SELECT 1
  FROM household_head_term ht
  WHERE ht.household_id = d.household_id
    AND ht.person_id = d.head_id
    AND ht.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
);

INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period, change_note)
SELECT d.apartment_id, d.head_id, daterange(DATE '2026-11-01', NULL, '[)'), 'Synthetic local demo fixture'
FROM demo_households d
WHERE NOT EXISTS (
  SELECT 1
  FROM apartment_ownership o
  WHERE o.apartment_id = d.apartment_id
    AND o.owner_person_id = d.head_id
    AND o.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
);

INSERT INTO household_occupancy (household_id, apartment_id, occupancy_type, valid_period)
SELECT d.household_id, d.apartment_id, 'OWNER_OCCUPIED', daterange(DATE '2026-11-01', NULL, '[)')
FROM demo_households d
WHERE NOT EXISTS (
  SELECT 1
  FROM household_occupancy o
  WHERE o.household_id = d.household_id
    AND o.apartment_id = d.apartment_id
    AND o.occupancy_type = 'OWNER_OCCUPIED'
    AND o.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
);

DO $$
BEGIN
  IF (SELECT count(*) FROM apartment WHERE code IN ('DEMO-101', 'DEMO-102')) <> 2
     OR (SELECT count(*) FROM person WHERE national_id IN ('990000000101', '990000000102', '990000000103', '990000000104')) <> 4
     OR (
       SELECT count(DISTINCT ht.household_id)
       FROM household_head_term ht
       JOIN person p ON p.id = ht.person_id
       WHERE p.national_id IN ('990000000101', '990000000103')
         AND ht.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
     ) <> 2
     OR (
       SELECT count(*)
       FROM household_membership m
       JOIN person p ON p.id = m.person_id
       WHERE p.national_id IN ('990000000101', '990000000102', '990000000103', '990000000104')
         AND m.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
     ) <> 4
     OR (
       SELECT count(*)
       FROM apartment_ownership o
       JOIN apartment a ON a.id = o.apartment_id
       WHERE a.code IN ('DEMO-101', 'DEMO-102')
         AND o.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
     ) <> 2
     OR (
       SELECT count(*)
       FROM household_occupancy o
       JOIN apartment a ON a.id = o.apartment_id
       WHERE a.code IN ('DEMO-101', 'DEMO-102')
         AND o.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
     ) <> 2
  THEN
    RAISE EXCEPTION 'Demo dataset verification failed; transaction will roll back';
  END IF;
END
$$;

COMMIT;

SELECT
  (SELECT count(*) FROM apartment WHERE code IN ('DEMO-101', 'DEMO-102')) AS demo_apartments,
  (SELECT count(*) FROM person WHERE national_id IN ('990000000101', '990000000102', '990000000103', '990000000104')) AS demo_people,
  (
    SELECT count(DISTINCT ht.household_id)
    FROM household_head_term ht
    JOIN person p ON p.id = ht.person_id
    WHERE p.national_id IN ('990000000101', '990000000103')
      AND ht.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
  ) AS demo_households,
  (
    SELECT count(*)
    FROM apartment_ownership o
    JOIN apartment a ON a.id = o.apartment_id
    WHERE a.code IN ('DEMO-101', 'DEMO-102')
      AND o.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
  ) AS demo_owners,
  (
    SELECT count(*)
    FROM household_occupancy o
    JOIN apartment a ON a.id = o.apartment_id
    WHERE a.code IN ('DEMO-101', 'DEMO-102')
      AND o.valid_period = daterange(DATE '2026-11-01', NULL, '[)')
  ) AS demo_occupancies;
