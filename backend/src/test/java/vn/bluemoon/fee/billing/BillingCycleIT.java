package vn.bluemoon.fee.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** Real HTTP and PostgreSQL 18; every fixture is removed after each case. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class BillingCycleIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final List<UUID> cycles = new ArrayList<>();
  private final List<UUID> rates = new ArrayList<>();
  private final List<UUID> apartments = new ArrayList<>();
  private final List<UUID> people = new ArrayList<>();
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);

  @AfterEach
  void cleanUp() {
    for (UUID id : cycles) {
      jdbc.update("DELETE FROM mandatory_charge WHERE billing_cycle_id = ?", id);
      jdbc.update("DELETE FROM billing_cycle WHERE id = ?", id);
    }
    for (UUID id : rates) jdbc.update("DELETE FROM fee_rate WHERE id = ?", id);
    for (UUID id : apartments) {
      jdbc.update("DELETE FROM apartment_ownership WHERE apartment_id = ?", id);
      jdbc.update("DELETE FROM apartment WHERE id = ?", id);
    }
    for (UUID id : people) jdbc.update("DELETE FROM person WHERE id = ?", id);
  }

  @Test
  void previewsConfirmsAndListsChargesIdempotently() {
    Fixture fixture = fixture(1, new BigDecimal("50.10"), true);
    LocalDate month = month(1);
    addRates(month);
    LocalDate dueDate = month.plusDays(14);

    ResponseEntity<JsonNode> preview = http.getForEntity(
        "/api/v1/billing-cycles/preview?month=" + month, JsonNode.class);
    assertThat(preview.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode previewApartment = findApartment(preview.getBody(), fixture.apartment());
    assertThat(previewApartment).isNotNull();
    assertThat(previewApartment.get("charges").get(0).get("amountDue").asLong()).isEqualTo(125501);
    assertThat(previewApartment.get("charges").get(1).get("amountDue").asLong()).isEqualTo(350700);

    ResponseEntity<JsonNode> confirmed = confirm(month, dueDate);
    assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    UUID cycleId = UUID.fromString(confirmed.getBody().get("id").asText());
    cycles.add(cycleId);
    assertThat(confirmed.getBody().get("chargeCount").asLong()).isEqualTo(2);
    assertThat(confirmed.getBody().get("totalAmountDue").asLong()).isEqualTo(476201);
    assertThat(jdbc.queryForObject(
        "SELECT confirmed_by = (SELECT id FROM account WHERE email = 'it-staff@example.invalid') FROM billing_cycle WHERE id = ?",
        Boolean.class, cycleId)).isTrue();
    assertThat(jdbc.queryForObject(
        "SELECT count(*) FROM mandatory_charge WHERE billing_cycle_id = ? AND created_by = (SELECT id FROM account WHERE email = 'it-staff@example.invalid')",
        Long.class, cycleId)).isEqualTo(2);

    ResponseEntity<JsonNode> repeated = confirm(month, dueDate.plusDays(1));
    assertThat(repeated.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(repeated.getBody().get("id").asText()).isEqualTo(cycleId.toString());
    assertThat(jdbc.queryForObject(
        "SELECT count(*) FROM mandatory_charge WHERE billing_cycle_id = ?", Long.class, cycleId))
        .isEqualTo(2);

    ResponseEntity<JsonNode> charges = http.getForEntity(
        "/api/v1/mandatory-charges?billingMonth=" + month + "&size=100", JsonNode.class);
    assertThat(charges.getStatusCode()).isEqualTo(HttpStatus.OK);
    List<JsonNode> apartmentCharges = new ArrayList<>();
    for (JsonNode item : charges.getBody().get("items")) {
      if (item.get("apartmentId").asText().equals(fixture.apartment().toString())) {
        apartmentCharges.add(item);
      }
    }
    assertThat(apartmentCharges).hasSize(2);
    for (JsonNode item : apartmentCharges) {
      assertThat(item.get("billingCycleId").asText()).isEqualTo(cycleId.toString());
      assertThat(item.get("paymentStatus").asText()).isEqualTo("UNPAID");
      assertThat(item.get("outstandingAmount").asLong()).isEqualTo(item.get("amountDue").asLong());
    }

    assertThat(http.getForEntity("/api/v1/billing-cycles/" + cycleId, JsonNode.class)
        .getBody().get("dueDate").asText()).isEqualTo(dueDate.toString());
    ResponseEntity<JsonNode> list = http.getForEntity(
        "/api/v1/billing-cycles?monthFrom=" + month + "&monthTo=" + month, JsonNode.class);
    assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(list.getBody().get("items").get(0).get("id").asText()).isEqualTo(cycleId.toString());
  }

  @Test
  void blocksOwnerlessApartmentsAndMissingRates() {
    Fixture fixture = fixture(2, new BigDecimal("60.00"), false);
    LocalDate month = month(2);

    ResponseEntity<JsonNode> missingRate = http.getForEntity(
        "/api/v1/billing-cycles/preview?month=" + month, JsonNode.class);
    assertThat(missingRate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(missingRate.getBody().get("error").get("code").asText())
        .isEqualTo("FEE_RATE_MISSING");

    addRates(month);
    ResponseEntity<JsonNode> preview = http.getForEntity(
        "/api/v1/billing-cycles/preview?month=" + month, JsonNode.class);
    assertThat(preview.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(findApartment(preview.getBody(), fixture.apartment())).isNull();
    boolean warned = false;
    for (JsonNode warning : preview.getBody().get("warnings")) {
      if (warning.get("apartmentId").asText().equals(fixture.apartment().toString())) {
        warned = true;
        assertThat(warning.get("code").asText()).isEqualTo("APARTMENT_WITHOUT_OWNER");
      }
    }
    assertThat(warned).isTrue();

    ResponseEntity<JsonNode> blocked = confirm(month, month.plusDays(14));
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(blocked.getBody().get("error").get("code").asText())
        .isEqualTo("APARTMENT_WITHOUT_OWNER");
    assertThat(blocked.getBody().get("error").get("details").get(0).get("message").asText())
        .isEqualTo(fixture.code());
    assertThat(jdbc.queryForObject(
        "SELECT count(*) FROM billing_cycle WHERE billing_month = ?", Long.class, month))
        .isZero();
  }

  @Test
  void validatesMonthsDueDatesSortAndPagination() {
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        http.getForEntity("/api/v1/billing-cycles/preview?month=" + year + "-01-15",
            JsonNode.class));
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        confirm(LocalDate.of(year, 1, 15), LocalDate.of(year, 1, 20)));
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        confirm(month(3), month(3).minusDays(1)));
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        http.getForEntity("/api/v1/billing-cycles?monthFrom=" + month(2) + "&monthTo=" + month(1),
            JsonNode.class));
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        http.getForEntity("/api/v1/billing-cycles?sort=confirmedBy,asc", JsonNode.class));
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        http.getForEntity("/api/v1/billing-cycles?size=101", JsonNode.class));
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        http.getForEntity("/api/v1/mandatory-charges?billingMonth=" + year + "-01-15",
            JsonNode.class));
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        http.getForEntity("/api/v1/mandatory-charges?status=OPEN", JsonNode.class));
    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
        http.getForEntity("/api/v1/mandatory-charges?paymentStatus=OPEN", JsonNode.class));
  }

  private void assertEquals(HttpStatus expected, ResponseEntity<JsonNode> response) {
    assertThat(response.getStatusCode()).isEqualTo(expected);
  }

  private ResponseEntity<JsonNode> confirm(LocalDate month, LocalDate dueDate) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("month", month.toString());
    body.put("dueDate", dueDate.toString());
    ResponseEntity<JsonNode> response = http.postForEntity(
        "/api/v1/billing-cycles", body, JsonNode.class);
    if (response.getStatusCode() == HttpStatus.CREATED) {
      cycles.add(UUID.fromString(response.getBody().get("id").asText()));
    }
    return response;
  }

  private JsonNode findApartment(JsonNode preview, UUID apartmentId) {
    for (JsonNode item : preview.get("apartments")) {
      if (item.get("apartmentId").asText().equals(apartmentId.toString())) return item;
    }
    return null;
  }

  private Fixture fixture(int monthNumber, BigDecimal area, boolean withOwner) {
    LocalDate month = month(monthNumber);
    UUID person = jdbc.queryForObject("""
        INSERT INTO person (full_name, search_name)
        VALUES ('E2 Owner', 'e2 owner')
        RETURNING id
        """, UUID.class);
    people.add(person);
    String code = "E2" + UUID.randomUUID().toString().replace("-", "")
        .substring(0, 10).toUpperCase(java.util.Locale.ROOT);
    UUID apartment = jdbc.queryForObject("""
        INSERT INTO apartment (code, floor, area_square_meters)
        VALUES (?, 1, ?)
        RETURNING id
        """, UUID.class, code, area);
    apartments.add(apartment);
    if (withOwner) {
      jdbc.update("""
          INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period)
          VALUES (?, ?, daterange(?, NULL, '[)'))
          """, apartment, person, month);
    }
    return new Fixture(person, apartment, code);
  }

  private void addRates(LocalDate month) {
    addRate("SERVICE_FEE", 2505, month);
    addRate("MANAGEMENT_FEE", 7000, month);
  }

  private UUID addRate(String code, long rate, LocalDate month) {
    UUID id = jdbc.queryForObject("""
        INSERT INTO fee_rate (fee_code, rate_vnd_per_square_meter, valid_months)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        RETURNING id
        """, UUID.class, code, rate, month);
    rates.add(id);
    return id;
  }

  private LocalDate month(int month) {
    return LocalDate.of(year, month, 1);
  }

  private record Fixture(UUID person, UUID apartment, String code) {}
}
