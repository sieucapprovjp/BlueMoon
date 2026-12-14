package vn.bluemoon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class DatabaseSchemaIT {
  private static final List<String> DOMAIN_TABLES = List.of(
      "account",
      "account_activation_token",
      "account_password_reset_token",
      "refresh_session",
      "account_status_event",
      "resident_account",
      "resident_account_activation_token",
      "resident_refresh_session",
      "person",
      "apartment",
      "apartment_ownership",
      "household",
      "household_occupancy",
      "household_membership",
      "household_head_term",
      "temporary_absence",
      "temporary_residence",
      "fee_rate",
      "billing_cycle",
      "mandatory_charge",
      "payment_receipt",
      "payment_allocation",
      "payment_receipt_reversal",
      "contribution_campaign",
      "contribution_receipt",
      "contribution_receipt_reversal",
      "vehicle",
      "vehicle_registration",
      "vehicle_fee_rate",
      "parking_charge",
      "utility_notice",
      "utility_charge");

  @Autowired JdbcTemplate jdbc;
  @Autowired DataSource dataSource;
  @Autowired Flyway flyway;

  @Test
  void installsTheApprovedSchemaAndInfrastructure() {
    var tables = jdbc.queryForList(
        """
        SELECT table_name
        FROM information_schema.tables
        WHERE table_schema = 'public'
          AND table_type = 'BASE TABLE'
          AND table_name <> 'flyway_schema_history'
        """,
        String.class);

    assertThat(tables).containsExactlyInAnyOrderElementsOf(DOMAIN_TABLES);
    assertThat(DOMAIN_TABLES).hasSize(32);
    assertThat(jdbc.queryForList(
        "SELECT extname FROM pg_extension WHERE extname IN ('btree_gist', 'pg_trgm')", String.class))
        .containsExactlyInAnyOrder("btree_gist", "pg_trgm");
    assertThat(jdbc.queryForList(
        """
        SELECT sequence_name
        FROM information_schema.sequences
        WHERE sequence_schema = 'public'
        """,
        String.class))
        .contains("payment_receipt_number_seq", "contribution_receipt_number_seq");
    assertThat(jdbc.queryForObject("SELECT uuid_extract_version(uuidv7())", Integer.class)).isEqualTo(7);
    assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
  }

  @Test
  void migratesAFormerV1SchemaThroughEveryReservedVersion() {
    String schema = "migration_it_" + UUID.randomUUID().toString().replace("-", "");
    Flyway versionOne = isolatedFlyway(schema, "1", false);

    try {
      assertThat(versionOne.migrate().migrationsExecuted).isEqualTo(1);
      assertThat(isolatedFlyway(schema, "2", false).migrate().migrationsExecuted).isEqualTo(1);
      assertThat(isolatedFlyway(schema, "3", false).migrate().migrationsExecuted).isEqualTo(1);
      assertThat(isolatedFlyway(schema, "4", false).migrate().migrationsExecuted).isEqualTo(1);
      assertThat(isolatedFlyway(schema, "5", false).migrate().migrationsExecuted).isEqualTo(1);
      assertThat(isolatedFlyway(schema, "6", false).migrate().migrationsExecuted).isEqualTo(1);
      assertThat(isolatedFlyway(schema, "7", false).migrate().migrationsExecuted).isEqualTo(1);
      assertThat(isolatedFlyway(schema, "8", false).migrate().migrationsExecuted).isEqualTo(1);
      Flyway latest = isolatedFlyway(schema, null, false);
      assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
      assertThat(latest.validateWithResult().validationSuccessful).isTrue();
    } finally {
      isolatedFlyway(schema, null, true).clean();
    }
  }

  @Test
  void upgradingV7KeepsExistingAllocationsAsMandatoryAndEnforcesOneChargePerAllocation() {
    String schema = "migration_it_" + UUID.randomUUID().toString().replace("-", "");
    try {
      assertThat(isolatedFlyway(schema, "7", false).migrate().migrationsExecuted).isEqualTo(7);
      try (var connection = new org.springframework.jdbc.datasource.SingleConnectionDataSource(
          dataSource.getConnection(), true)) {
        JdbcTemplate legacy = new JdbcTemplate(connection);
        legacy.execute("SET search_path TO " + schema + ", public");
        UUID account = legacy.queryForObject("""
            INSERT INTO account (email, full_name, password_hash, role, status, activated_at)
            VALUES ('legacy@example.com', 'Legacy', 'encoded', 'STAFF', 'ACTIVE', CURRENT_TIMESTAMP)
            RETURNING id
            """, UUID.class);
        UUID person = legacy.queryForObject(
            "INSERT INTO person (full_name, search_name) VALUES ('Legacy Owner', 'legacy owner') RETURNING id",
            UUID.class);
        UUID apartment = legacy.queryForObject(
            "INSERT INTO apartment (code, floor, area_square_meters) VALUES ('L101', 1, 50.00) RETURNING id",
            UUID.class);
        UUID rate = legacy.queryForObject("""
            INSERT INTO fee_rate (fee_code, rate_vnd_per_square_meter, valid_months, created_by, updated_by)
            VALUES ('SERVICE_FEE', 2505, daterange('2099-01-01', NULL, '[)'), ?, ?) RETURNING id
            """, UUID.class, account, account);
        UUID cycle = legacy.queryForObject("""
            INSERT INTO billing_cycle (billing_month, due_date, confirmed_by)
            VALUES ('2099-01-01', '2099-01-15', ?) RETURNING id
            """, UUID.class, account);
        UUID charge = legacy.queryForObject("""
            INSERT INTO mandatory_charge (billing_cycle_id, apartment_id, owner_person_id, fee_rate_id,
              fee_code, area_square_meters, rate_vnd_per_square_meter, amount_due, created_by)
            VALUES (?, ?, ?, ?, 'SERVICE_FEE', 50.00, 2505, 125250, ?) RETURNING id
            """, UUID.class, cycle, apartment, person, rate, account);
        UUID receipt = legacy.queryForObject("""
            INSERT INTO payment_receipt (total_amount, paid_at, payment_method, payer_name, collected_by)
            VALUES (125250, CURRENT_TIMESTAMP, 'CASH', 'Legacy Payer', ?) RETURNING id
            """, UUID.class, account);
        legacy.update("INSERT INTO payment_allocation (payment_receipt_id, mandatory_charge_id, amount) VALUES (?, ?, 125250)",
            receipt, charge);

        assertThat(isolatedFlyway(schema, null, false).migrate().migrationsExecuted).isEqualTo(2);

        // V9: an existing cycle is not parking-confirmed, and the marker columns are set together.
        assertThat(legacy.queryForObject(
            "SELECT parking_confirmed_at IS NULL AND parking_confirmed_by IS NULL FROM billing_cycle",
            Boolean.class)).isTrue();
        assertThatThrownBy(() -> legacy.update(
            "UPDATE billing_cycle SET parking_confirmed_at = CURRENT_TIMESTAMP")).isInstanceOf(
            DataIntegrityViolationException.class);
        assertThat(legacy.queryForObject("SELECT charge_family FROM payment_allocation", String.class))
            .isEqualTo("MANDATORY");
        assertThat(legacy.queryForObject("SELECT mandatory_charge_id FROM payment_allocation", UUID.class))
            .isEqualTo(charge);
        assertThat(legacy.queryForObject(
            "SELECT parking_charge_id IS NULL AND utility_charge_id IS NULL FROM payment_allocation",
            Boolean.class)).isTrue();
        // An allocation names exactly one charge of the declared family.
        assertThatThrownBy(() -> legacy.update("""
            INSERT INTO payment_allocation (payment_receipt_id, charge_family, amount) VALUES (?, 'PARKING', 1)
            """, receipt)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> legacy.update("""
            INSERT INTO payment_allocation (payment_receipt_id, charge_family, mandatory_charge_id, parking_charge_id, amount)
            VALUES (?, 'MANDATORY', ?, ?, 1)
            """, receipt, charge, UUID.randomUUID())).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(isolatedFlyway(schema, null, false).validateWithResult().validationSuccessful).isTrue();
      }
    } catch (java.sql.SQLException ex) {
      throw new IllegalStateException(ex);
    } finally {
      isolatedFlyway(schema, null, true).clean();
    }
  }

  @Test
  void relaxesFeeConfigurationActorColumnsUntilAuthentication() {
    var nullableColumns = jdbc.queryForList(
        """
        SELECT table_name || '.' || column_name || '=' || is_nullable
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name IN ('fee_rate', 'contribution_campaign')
          AND column_name IN ('created_by', 'updated_by')
        """,
        String.class);

    assertThat(nullableColumns).hasSize(4).allMatch(entry -> entry.endsWith("=YES"));
  }

  @Test
  void relaxesBillingActorColumnsUntilAuthentication() {
    var nullableColumns = jdbc.queryForList(
        """
        SELECT table_name || '.' || column_name || '=' || is_nullable
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND ((table_name = 'billing_cycle' AND column_name = 'confirmed_by')
            OR (table_name = 'mandatory_charge' AND column_name = 'created_by'))
        """,
        String.class);

    assertThat(nullableColumns).hasSize(2).allMatch(entry -> entry.endsWith("=YES"));
    String voidState = jdbc.queryForObject(
        "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'ck_mandatory_charge_void_state'",
        String.class);
    assertThat(voidState).doesNotContain("voided_by IS NOT NULL");
  }

  @Test
  @Transactional
  void rejectsOverlappingApartmentOwnership() {
    UUID ownerOne = insertPerson("Nguyen Van A", "nguyen van a", "owner-a@example.com", "000000000001");
    UUID ownerTwo = insertPerson("Nguyen Van B", "nguyen van b", "owner-b@example.com", "000000000002");
    // Unique per run: the local database may already hold demo rows, and this
    // test only needs a code that satisfies the unique/normalized constraint.
    String code = "OWN" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    UUID apartment = jdbc.queryForObject(
        "INSERT INTO apartment (code, floor, area_square_meters) VALUES (?, 1, 72.50) RETURNING id",
        UUID.class, code);
    jdbc.update(
        "INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period) VALUES (?, ?, daterange('2026-01-01', '2027-01-01', '[)'))",
        apartment,
        ownerOne);

    assertThatThrownBy(() -> jdbc.update(
        "INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period) VALUES (?, ?, daterange('2026-06-01', NULL, '[)'))",
        apartment,
        ownerTwo))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @Transactional
  void requiresAHouseholdHeadTermToBeCoveredByMembership() {
    UUID person = insertPerson("Tran Thi C", "tran thi c", "head-c@example.com", "000000000003");
    UUID household = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    jdbc.update(
        "INSERT INTO household_membership (household_id, person_id, valid_period) VALUES (?, ?, daterange('2026-01-01', '2026-07-01', '[)'))",
        household,
        person);

    assertThatThrownBy(() -> jdbc.update(
        "INSERT INTO household_head_term (household_id, person_id, valid_period) VALUES (?, ?, daterange('2026-01-01', '2027-01-01', '[)'))",
        household,
        person))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @Transactional
  void generatesDistinctReceiptPrefixesFromIndependentSequences() {
    UUID collector = jdbc.queryForObject(
        """
        INSERT INTO account (email, full_name, password_hash, role, status, activated_at)
        VALUES ('collector@example.com', 'Collector', 'encoded', 'STAFF', 'ACTIVE', CURRENT_TIMESTAMP)
        RETURNING id
        """,
        UUID.class);
    String paymentNumber = jdbc.queryForObject(
        """
        INSERT INTO payment_receipt (total_amount, paid_at, payment_method, payer_name, collected_by)
        VALUES (100000, CURRENT_TIMESTAMP, 'CASH', 'Nguyen Van A', ?)
        RETURNING receipt_number
        """,
        String.class,
        collector);
    UUID campaign = jdbc.queryForObject(
        """
        INSERT INTO contribution_campaign
          (name, start_date, end_date, status, created_by, updated_by)
        VALUES ('Community fund', CURRENT_DATE, CURRENT_DATE, 'ACTIVE', ?, ?)
        RETURNING id
        """,
        UUID.class,
        collector,
        collector);
    UUID apartment = jdbc.queryForObject(
        "INSERT INTO apartment (code, floor, area_square_meters) VALUES ('B202', 2, 68.00) RETURNING id",
        UUID.class);
    UUID household = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    UUID occupancy = jdbc.queryForObject(
        """
        INSERT INTO household_occupancy (household_id, apartment_id, occupancy_type, valid_period)
        VALUES (?, ?, 'TENANT', daterange(CURRENT_DATE, CURRENT_DATE + 1, '[)'))
        RETURNING id
        """,
        UUID.class,
        household,
        apartment);
    String contributionNumber = jdbc.queryForObject(
        """
        INSERT INTO contribution_receipt
          (contribution_campaign_id, household_occupancy_id, amount, paid_at, payment_method, payer_name, collected_by)
        VALUES (?, ?, 50000, CURRENT_TIMESTAMP, 'BANK_TRANSFER', 'Tran Thi C', ?)
        RETURNING receipt_number
        """,
        String.class,
        campaign,
        occupancy,
        collector);

    assertThat(paymentNumber).matches("PAY-[0-9]{10}");
    assertThat(contributionNumber).matches("CON-[0-9]{10}");
  }

  private UUID insertPerson(String fullName, String searchName, String email, String nationalId) {
    return jdbc.queryForObject(
        """
        INSERT INTO person (full_name, search_name, email, national_id)
        VALUES (?, ?, ?, ?)
        RETURNING id
        """,
        UUID.class,
        fullName,
        searchName,
        email,
        nationalId);
  }

  private Flyway isolatedFlyway(String schema, String target, boolean cleanEnabled) {
    var configuration = Flyway.configure()
        .dataSource(dataSource)
        .locations("classpath:db/migration")
        .schemas(schema)
        .createSchemas(true)
        .cleanDisabled(!cleanEnabled)
        .outOfOrder(false);
    if (target != null) {
      configuration.target(MigrationVersion.fromVersion(target));
    }
    return configuration.load();
  }
}
