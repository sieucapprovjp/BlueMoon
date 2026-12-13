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
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** Real HTTP and PostgreSQL 18; every fixture is removed after each case. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class MandatoryChargeIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final List<UUID> cycles = new ArrayList<>();
  private final List<UUID> rates = new ArrayList<>();
  private final List<UUID> apartments = new ArrayList<>();
  private final List<UUID> people = new ArrayList<>();
  private final List<UUID> accounts = new ArrayList<>();
  private final List<UUID> receipts = new ArrayList<>();
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);

  @AfterEach
  void cleanUp() {
    for (UUID id : receipts) {
      jdbc.update("DELETE FROM payment_receipt_reversal WHERE payment_receipt_id = ?", id);
      jdbc.update("DELETE FROM payment_allocation WHERE payment_receipt_id = ?", id);
      jdbc.update("DELETE FROM payment_receipt WHERE id = ?", id);
    }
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
    for (UUID id : accounts) jdbc.update("DELETE FROM account WHERE id = ?", id);
  }

  @Test
  void voidsAndReplacesOneChargeWithSnapshotGuards() {
    Setup setup = setup(month(3), new BigDecimal("50.10"));
    assertThat(setup.serviceAmount()).isEqualTo(125501);
    assertThat(setup.managementAmount()).isEqualTo(350700);

    ResponseEntity<JsonNode> voided = post("/api/v1/mandatory-charges/"
        + setup.serviceChargeId() + "/void", Map.of("reason", "Wrong owner snapshot"));
    assertThat(voided.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(voided.getBody().get("lifecycleStatus").asText()).isEqualTo("VOID");
    assertThat(voided.getBody().get("voidReason").asText()).isEqualTo("Wrong owner snapshot");
    assertThat(voided.getBody().get("voidedAt").asText()).isNotBlank();
    assertThat(jdbc.queryForObject(
        "SELECT voided_by = (SELECT id FROM account WHERE email = 'it-staff@example.invalid') FROM mandatory_charge WHERE id = ?",
        Boolean.class, setup.serviceChargeId())).isTrue();

    ResponseEntity<JsonNode> again = post("/api/v1/mandatory-charges/"
        + setup.serviceChargeId() + "/void", Map.of("reason", "Again"));
    assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(again.getBody().get("error").get("code").asText())
        .isEqualTo("CHARGE_ALREADY_VOID");

    ResponseEntity<JsonNode> replacement = post("/api/v1/mandatory-charges/"
        + setup.serviceChargeId() + "/replacement", null);
    assertThat(replacement.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(replacement.getBody().get("lifecycleStatus").asText()).isEqualTo("ACTIVE");
    assertThat(replacement.getBody().get("replacesChargeId").asText())
        .isEqualTo(setup.serviceChargeId().toString());
    assertThat(replacement.getBody().get("amountDue").asLong()).isEqualTo(125501);
    UUID replacementId = UUID.fromString(replacement.getBody().get("id").asText());
    assertThat(jdbc.queryForObject(
        "SELECT created_by = (SELECT id FROM account WHERE email = 'it-staff@example.invalid') FROM mandatory_charge WHERE id = ?",
        Boolean.class, replacementId)).isTrue();

    ResponseEntity<JsonNode> replacedAgain = post("/api/v1/mandatory-charges/"
        + setup.serviceChargeId() + "/replacement", null);
    assertThat(replacedAgain.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(replacedAgain.getBody().get("error").get("code").asText())
        .isEqualTo("CHARGE_ALREADY_REPLACED");

    ResponseEntity<JsonNode> activeReplacement = post("/api/v1/mandatory-charges/"
        + setup.managementChargeId() + "/replacement", null);
    assertThat(activeReplacement.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(activeReplacement.getBody().get("error").get("code").asText())
        .isEqualTo("CHARGE_NOT_VOID");

    assertThat(cycleChargeCount(setup.cycleId())).isEqualTo(2);
    assertThat(post("/api/v1/mandatory-charges/" + replacementId + "/void",
        Map.of("reason", "Replacement wrong too")).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(cycleChargeCount(setup.cycleId())).isEqualTo(1);
  }

  @Test
  void paymentStatesAndVoidGuardFollowNonReversedAllocations() {
    Setup setup = setup(month(4), new BigDecimal("50.10"));
    UUID account = insertAccount();

    UUID receipt = insertReceipt(50000, account);
    allocate(receipt, setup.serviceChargeId(), 50000);

    JsonNode partiallyPaid = getCharge(setup.serviceChargeId());
    assertThat(partiallyPaid.get("paymentStatus").asText()).isEqualTo("PARTIALLY_PAID");
    assertThat(partiallyPaid.get("paidAmount").asLong()).isEqualTo(50000);
    assertThat(partiallyPaid.get("outstandingAmount").asLong()).isEqualTo(75501);

    ResponseEntity<JsonNode> blocked = post("/api/v1/mandatory-charges/"
        + setup.serviceChargeId() + "/void", Map.of("reason", "Wrong owner"));
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(blocked.getBody().get("error").get("code").asText())
        .isEqualTo("CHARGE_HAS_EFFECTIVE_ALLOCATION");

    jdbc.update("""
        INSERT INTO payment_receipt_reversal (payment_receipt_id, reason, reversed_by)
        VALUES (?, 'Wrong amount', ?)
        """, receipt, account);
    JsonNode reopened = getCharge(setup.serviceChargeId());
    assertThat(reopened.get("paymentStatus").asText()).isEqualTo("UNPAID");
    assertThat(reopened.get("paidAmount").asLong()).isZero();

    assertThat(post("/api/v1/mandatory-charges/" + setup.serviceChargeId() + "/void",
        Map.of("reason", "Now allowed")).getStatusCode()).isEqualTo(HttpStatus.OK);

    UUID paidReceipt = insertReceipt(setup.managementAmount(), account);
    allocate(paidReceipt, setup.managementChargeId(), setup.managementAmount());
    JsonNode paid = getCharge(setup.managementChargeId());
    assertThat(paid.get("paymentStatus").asText()).isEqualTo("PAID");
    assertThat(paid.get("outstandingAmount").asLong()).isZero();
  }

  @Test
  void marksPastDueUnpaidChargesOverdueAndFiltersByPaymentState() {
    LocalDate pastMonth = LocalDate.of(2001, 1, 1);
    Setup setup = setup(pastMonth, new BigDecimal("50.10"));

    JsonNode charge = getCharge(setup.serviceChargeId());
    assertThat(charge.get("paymentStatus").asText()).isEqualTo("OVERDUE");

    ResponseEntity<JsonNode> overdue = http.getForEntity(
        "/api/v1/mandatory-charges?billingMonth=" + pastMonth
            + "&paymentStatus=OVERDUE&size=100", JsonNode.class);
    assertThat(overdue.getStatusCode()).isEqualTo(HttpStatus.OK);
    boolean found = false;
    for (JsonNode item : overdue.getBody().get("items")) {
      if (item.get("id").asText().equals(setup.serviceChargeId().toString())) found = true;
    }
    assertThat(found).isTrue();

    ResponseEntity<JsonNode> unpaid = http.getForEntity(
        "/api/v1/mandatory-charges?billingMonth=" + pastMonth
            + "&paymentStatus=UNPAID&size=100", JsonNode.class);
    assertThat(unpaid.getStatusCode()).isEqualTo(HttpStatus.OK);
    for (JsonNode item : unpaid.getBody().get("items")) {
      assertThat(item.get("billingMonth").asText()).isEqualTo(pastMonth.toString());
    }
    assertThat(unpaid.getBody().get("items").size())
        .isLessThan(overdue.getBody().get("items").size());
  }

  private Setup setup(LocalDate month, BigDecimal area) {
    UUID person = jdbc.queryForObject("""
        INSERT INTO person (full_name, search_name)
        VALUES ('E2 Charge Owner', 'e2 charge owner')
        RETURNING id
        """, UUID.class);
    people.add(person);
    String code = "E2C" + UUID.randomUUID().toString().replace("-", "")
        .substring(0, 9).toUpperCase(java.util.Locale.ROOT);
    UUID apartment = jdbc.queryForObject("""
        INSERT INTO apartment (code, floor, area_square_meters)
        VALUES (?, 1, ?)
        RETURNING id
        """, UUID.class, code, area);
    apartments.add(apartment);
    jdbc.update("""
        INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        """, apartment, person, month);
    addRate("SERVICE_FEE", 2505, month);
    addRate("MANAGEMENT_FEE", 7000, month);

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("month", month.toString());
    body.put("dueDate", month.toString());
    ResponseEntity<JsonNode> confirmed = http.postForEntity(
        "/api/v1/billing-cycles", body, JsonNode.class);
    assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    UUID cycleId = UUID.fromString(confirmed.getBody().get("id").asText());
    cycles.add(cycleId);

    ResponseEntity<JsonNode> charges = http.getForEntity(
        "/api/v1/mandatory-charges?billingMonth=" + month + "&size=100", JsonNode.class);
    UUID serviceCharge = null;
    UUID managementCharge = null;
    long serviceAmount = 0;
    long managementAmount = 0;
    for (JsonNode item : charges.getBody().get("items")) {
      if (!item.get("apartmentId").asText().equals(apartment.toString())) continue;
      if ("SERVICE_FEE".equals(item.get("feeCode").asText())) {
        serviceCharge = UUID.fromString(item.get("id").asText());
        serviceAmount = item.get("amountDue").asLong();
      } else {
        managementCharge = UUID.fromString(item.get("id").asText());
        managementAmount = item.get("amountDue").asLong();
      }
    }
    return new Setup(cycleId, apartment, serviceCharge, serviceAmount,
        managementCharge, managementAmount);
  }

  private UUID insertAccount() {
    UUID account = jdbc.queryForObject("""
        INSERT INTO account (email, full_name, password_hash, role, status, activated_at)
        VALUES (?, 'E2 Collector', 'encoded', 'STAFF', 'ACTIVE', CURRENT_TIMESTAMP)
        RETURNING id
        """, UUID.class, "e2-" + UUID.randomUUID().toString().replace("-", "")
        + "@example.invalid");
    accounts.add(account);
    return account;
  }

  private UUID insertReceipt(long amount, UUID account) {
    UUID receipt = jdbc.queryForObject("""
        INSERT INTO payment_receipt
          (total_amount, paid_at, payment_method, payer_name, collected_by)
        VALUES (?, CURRENT_TIMESTAMP, 'CASH', 'E2 Payer', ?)
        RETURNING id
        """, UUID.class, amount, account);
    receipts.add(receipt);
    return receipt;
  }

  private void allocate(UUID receipt, UUID charge, long amount) {
    jdbc.update("""
        INSERT INTO payment_allocation (payment_receipt_id, mandatory_charge_id, amount)
        VALUES (?, ?, ?)
        """, receipt, charge, amount);
  }

  private JsonNode getCharge(UUID id) {
    ResponseEntity<JsonNode> response = http.getForEntity(
        "/api/v1/mandatory-charges/" + id, JsonNode.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private long cycleChargeCount(UUID cycleId) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM mandatory_charge WHERE billing_cycle_id = ? AND lifecycle_status = 'ACTIVE'",
        Long.class, cycleId);
  }

  private ResponseEntity<JsonNode> post(String path, Object body) {
    return http.exchange(path, HttpMethod.POST, new HttpEntity<>(body), JsonNode.class);
  }

  private void addRate(String code, long rate, LocalDate month) {
    UUID id = jdbc.queryForObject("""
        INSERT INTO fee_rate (fee_code, rate_vnd_per_square_meter, valid_months)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        RETURNING id
        """, UUID.class, code, rate, month);
    rates.add(id);
  }

  private LocalDate month(int month) {
    return LocalDate.of(year, month, 1);
  }

  private record Setup(UUID cycleId, UUID apartmentId, UUID serviceChargeId, long serviceAmount,
      UUID managementChargeId, long managementAmount) {}
}
