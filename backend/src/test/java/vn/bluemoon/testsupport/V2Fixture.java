package vn.bluemoon.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Fixtures for the v2.0 parking and utility integration tests. Everything is created with far-future
 * dates, tracked, and removed by {@link #cleanUp()} whatever the test did through the API.
 */
public class V2Fixture {
  private final JdbcTemplate jdbc;
  private final TestRestTemplate http;
  private final List<UUID> cycles = new ArrayList<>();
  private final List<UUID> apartments = new ArrayList<>();
  private final List<UUID> people = new ArrayList<>();
  private final List<UUID> households = new ArrayList<>();
  private final List<UUID> rates = new ArrayList<>();
  private final List<String> plates = new ArrayList<>();

  public V2Fixture(JdbcTemplate jdbc, TestRestTemplate http) {
    this.jdbc = jdbc;
    this.http = http;
  }

  /** An apartment occupied by a household since {@code since}; the owner is absent when null. */
  public record Home(UUID apartmentId, String apartmentCode, UUID householdId, UUID ownerId) {}

  public Home home(LocalDate since, boolean withOwner) {
    String code = "V2" + UUID.randomUUID().toString().replace("-", "").substring(0, 10)
        .toUpperCase(Locale.ROOT);
    UUID apartment = jdbc.queryForObject("""
        INSERT INTO apartment (code, floor, area_square_meters) VALUES (?, 1, ?) RETURNING id
        """, UUID.class, code, new BigDecimal("45.00"));
    apartments.add(apartment);
    UUID owner = null;
    if (withOwner) {
      owner = person("V2 Owner");
      jdbc.update("""
          INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period)
          VALUES (?, ?, daterange(CAST(? AS date), NULL, '[)'))
          """, apartment, owner, since);
    }
    UUID household = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    households.add(household);
    jdbc.update("""
        INSERT INTO household_occupancy (household_id, apartment_id, occupancy_type, valid_period)
        VALUES (?, ?, ?, daterange(CAST(? AS date), NULL, '[)'))
        """, household, apartment, withOwner ? "OWNER_OCCUPIED" : "TENANT", since);
    return new Home(apartment, code, household, owner);
  }

  public UUID person(String name) {
    UUID id = jdbc.queryForObject(
        "INSERT INTO person (full_name, search_name) VALUES (?, ?) RETURNING id", UUID.class, name,
        name.toLowerCase(Locale.ROOT));
    people.add(id);
    return id;
  }

  /** The staff account that owns fixture-created audit rows; created on first use. */
  public UUID staffAccount() {
    return jdbc.queryForObject("""
        INSERT INTO account(email, full_name, role, status, password_hash, activated_at)
        VALUES ('it-staff@example.invalid', 'IT Staff', 'STAFF', 'ACTIVE', 'not-a-real-hash', CURRENT_TIMESTAMP)
        ON CONFLICT (email) DO UPDATE SET email = EXCLUDED.email RETURNING id
        """, UUID.class);
  }

  /** A confirmed mandatory billing cycle row; the parking tests need only the cycle, not its charges. */
  public UUID cycle(LocalDate month, LocalDate dueDate) {
    UUID id = jdbc.queryForObject("""
        INSERT INTO billing_cycle (billing_month, due_date, confirmed_by) VALUES (?, ?, ?) RETURNING id
        """, UUID.class, month, dueDate, staffAccount());
    cycles.add(id);
    return id;
  }

  public JsonNode rate(String feeCode, long amount, LocalDate from, LocalDate to) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("feeCode", feeCode);
    body.put("rateVndPerVehicle", amount);
    body.put("effectiveFrom", from.toString());
    if (to != null) body.put("effectiveTo", to.toString());
    ResponseEntity<JsonNode> created = http.postForEntity("/api/v1/vehicle-fee-rates", body, JsonNode.class);
    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    rates.add(UUID.fromString(created.getBody().get("id").asText()));
    return created.getBody();
  }

  public ResponseEntity<JsonNode> register(String plate, String type, UUID household, LocalDate start) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("plateNumber", plate);
    body.put("vehicleType", type);
    body.put("householdId", household);
    body.put("startDate", start.toString());
    ResponseEntity<JsonNode> response = http.postForEntity("/api/v1/vehicles", body, JsonNode.class);
    if (response.getStatusCode() == HttpStatus.CREATED) {
      plates.add(response.getBody().get("plateNumber").asText());
    }
    return response;
  }

  /** Removes a plate that a test created indirectly, for example by renaming a registered vehicle. */
  public void track(String plate) {
    plates.add(plate);
  }

  public ResponseEntity<JsonNode> post(String path, Object body) {
    return http.exchange(path, HttpMethod.POST, new HttpEntity<>(body), JsonNode.class);
  }

  public ResponseEntity<JsonNode> patch(String path, Object body) {
    return http.exchange(path, HttpMethod.PATCH, new HttpEntity<>(body), JsonNode.class);
  }

  public ResponseEntity<JsonNode> get(String path) {
    return http.getForEntity(path, JsonNode.class);
  }

  public static String code(ResponseEntity<JsonNode> response) {
    return response.getBody().get("error").get("code").asText();
  }

  public void cleanUp() {
    UUID[] apartmentIds = apartments.toArray(UUID[]::new);
    UUID[] householdIds = households.toArray(UUID[]::new);
    List<UUID> receipts = jdbc.queryForList("""
        SELECT DISTINCT pa.payment_receipt_id FROM payment_allocation pa
        WHERE pa.parking_charge_id IN (SELECT id FROM parking_charge WHERE apartment_id = ANY (?))
           OR pa.utility_charge_id IN (SELECT id FROM utility_charge WHERE apartment_id = ANY (?))
           OR pa.mandatory_charge_id IN (SELECT id FROM mandatory_charge WHERE apartment_id = ANY (?))
        """, UUID.class, apartmentIds, apartmentIds, apartmentIds);
    for (UUID receipt : receipts) {
      jdbc.update("DELETE FROM payment_receipt_reversal WHERE payment_receipt_id = ?", receipt);
      jdbc.update("DELETE FROM payment_allocation WHERE payment_receipt_id = ?", receipt);
      jdbc.update("DELETE FROM payment_receipt WHERE id = ?", receipt);
    }
    jdbc.update("DELETE FROM parking_charge WHERE apartment_id = ANY (?)", (Object) apartmentIds);
    jdbc.update("DELETE FROM utility_charge WHERE apartment_id = ANY (?)", (Object) apartmentIds);
    jdbc.update("DELETE FROM utility_notice WHERE apartment_id = ANY (?)", (Object) apartmentIds);
    jdbc.update("DELETE FROM vehicle_registration WHERE household_id = ANY (?)", (Object) householdIds);
    for (String plate : plates) {
      jdbc.update("DELETE FROM vehicle_registration WHERE vehicle_id IN (SELECT id FROM vehicle WHERE plate_number = ?)", plate);
      jdbc.update("DELETE FROM vehicle WHERE plate_number = ?", plate);
    }
    for (UUID id : rates) jdbc.update("DELETE FROM vehicle_fee_rate WHERE id = ?", id);
    for (UUID id : cycles) jdbc.update("DELETE FROM billing_cycle WHERE id = ?", id);
    for (UUID id : households) {
      jdbc.update("DELETE FROM household_occupancy WHERE household_id = ?", id);
      jdbc.update("DELETE FROM household WHERE id = ?", id);
    }
    for (UUID id : apartments) {
      jdbc.update("DELETE FROM apartment_ownership WHERE apartment_id = ?", id);
      jdbc.update("DELETE FROM apartment WHERE id = ?", id);
    }
    for (UUID id : people) jdbc.update("DELETE FROM person WHERE id = ?", id);
  }
}
