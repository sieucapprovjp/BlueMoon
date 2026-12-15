# Local Demo Dataset

The local database seed is an explicitly invoked SQL transaction. It creates only fictional
apartments, residents, households, ownership periods, and matching occupancies. It does not
create accounts, rates, billing cycles, charges, receipts, or modify existing apartments.

## Run on the current Windows Compose database

From the repository root, confirm the local PostgreSQL container is running with `docker compose
ps`, then run:

```powershell
Get-Content -Raw scripts/seed-demo-master-data.sql | docker exec -i bluemoon-postgres-1 psql -X -v ON_ERROR_STOP=1 -U bluemoon -d bluemoon
```

The SQL refuses databases other than `bluemoon`, uses one transaction and an advisory lock, and
verifies the inserted record counts before committing. It is safe to repeat: exact sample rows
are reused, while conflicting reserved demo identifiers cause the transaction to roll back.
Only the local `bluemoon-postgres-1` container should be targeted; never point this command at a
shared or production database.

## Full dataset for the active preview API

The preview API uses the separate `bluemoon_preview` database. This seed is restricted to that
database, uses fictional Vietnamese names and contact details, and never creates or changes login
accounts. It renames the earlier sample apartments and residents so no visible sample label says
`DEMO`, then adds temporary-absence and temporary-residence records, approved January 2027 fee
rates and charges, payment receipts for December utility notices, contribution records, vehicles
and parking charges.

From the repository root in Windows PowerShell:

```powershell
$containerSql = '/tmp/seed-demo-preview.sql'
docker cp scripts\seed-demo-preview.sql "bluemoon-postgres-1:$containerSql"
if ($LASTEXITCODE -ne 0) { throw "Could not copy the preview seed into PostgreSQL container" }
docker exec bluemoon-postgres-1 psql -X -v ON_ERROR_STOP=1 -U bluemoon -d bluemoon_preview -f $containerSql
$seedExitCode = $LASTEXITCODE
docker exec bluemoon-postgres-1 rm -f $containerSql
if ($seedExitCode -ne 0) { throw "Preview seed failed with exit code $seedExitCode" }
```

The preview seed is transactional, protected by an advisory lock, and safe to repeat. It refuses
to run against any database other than `bluemoon_preview`. January 2027 cycle and parking data
appear under that month; December utility and contribution activity uses December 2026.

## Basic dataset and billing limitation for `bluemoon`

The dataset includes apartments `DEMO-101` and `DEMO-102`, four synthetic residents with
`example.test` emails, two households, ownership, and owner-occupied periods from 2026-11-01.
All people use reserved synthetic national IDs.

The `bluemoon` database has three other non-retired apartments without ownership effective for
2027-01-01. The product requires a confirmed billing cycle to create charges for every
non-retired apartment, with an owner on the first day of the billing month. To preserve those
existing apartments and avoid an incomplete or invalid billing cycle, this seed does not create
rates, billing cycles, charges, or payment receipts. The existing apartments are left unchanged.
After running that basic seed, refresh the apartments, people, and households pages in the frontend.
