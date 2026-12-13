package vn.bluemoon.fee.statistics;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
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
import vn.bluemoon.testsupport.CollectionFixture;
import vn.bluemoon.testsupport.CollectionFixture.Billing;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** Real HTTP and PostgreSQL 18: statistics must follow receipts, reversals, and voided charges. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class FeeStatisticsIT {
  private static final LocalDate TODAY = LocalDate.now(CollectionFixture.BUILDING_ZONE);

  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private CollectionFixture fixture;
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);

  private CollectionFixture fixture() {
    if (fixture == null) fixture = new CollectionFixture(jdbc, http);
    return fixture;
  }

  @AfterEach
  void cleanUp() {
    if (fixture != null) fixture.cleanUp();
  }

  @Test
  void mandatoryStatisticsFollowReceiptsReversalsAndVoidedCharges() {
    LocalDate month = LocalDate.of(year, 8, 1);
    Billing billing = fixture().billing(month, new BigDecimal("50.10"));
    long serviceDue = jdbc.queryForObject("""
        SELECT sum(m.amount_due) FROM mandatory_charge m JOIN billing_cycle c ON c.id = m.billing_cycle_id
        WHERE c.billing_month = ? AND m.fee_code = 'SERVICE_FEE'
        """, Long.class, month);
    long managementDue = jdbc.queryForObject("""
        SELECT sum(m.amount_due) FROM mandatory_charge m JOIN billing_cycle c ON c.id = m.billing_cycle_id
        WHERE c.billing_month = ? AND m.fee_code = 'MANAGEMENT_FEE'
        """, Long.class, month);

    JsonNode untouched = stats(month);
    JsonNode service = row(untouched, "SERVICE_FEE");
    assertThat(service.get("amountDue").asLong()).isEqualTo(serviceDue);
    assertThat(service.get("netCollected").asLong()).isZero();
    assertThat(service.get("outstanding").asLong()).isEqualTo(serviceDue);
    assertThat(service.get("collectionRate").decimalValue()).isEqualByComparingTo("0.0000");
    assertThat(untouched.get("items").get(0).get("billingMonth").asText()).isEqualTo(month.toString());
    assertThat(untouched.get("items").get(0).get("feeCode").asText()).isEqualTo("MANAGEMENT_FEE");

    String paid = payment(billing.serviceChargeId(), 100000).get("id").asText();
    payment(billing.managementChargeId(), billing.managementAmount());

    JsonNode afterPayments = stats(month);
    JsonNode serviceAfter = row(afterPayments, "SERVICE_FEE");
    assertThat(serviceAfter.get("netCollected").asLong()).isEqualTo(100000);
    assertThat(serviceAfter.get("outstanding").asLong()).isEqualTo(serviceDue - 100000);
    BigDecimal expectedRate = BigDecimal.valueOf(100000)
        .divide(BigDecimal.valueOf(serviceDue), 4, java.math.RoundingMode.HALF_UP);
    assertThat(serviceAfter.get("collectionRate").decimalValue()).isEqualByComparingTo(expectedRate);
    JsonNode managementAfter = row(afterPayments, "MANAGEMENT_FEE");
    assertThat(managementAfter.get("netCollected").asLong()).isEqualTo(billing.managementAmount());
    assertThat(afterPayments.get("totals").get("netCollected").asLong())
        .isEqualTo(100000 + billing.managementAmount());
    assertThat(afterPayments.get("totals").get("amountDue").asLong())
        .isEqualTo(serviceDue + managementDue);

    // Only SERVICE_FEE when filtered.
    ResponseEntity<JsonNode> filtered = http.getForEntity("/api/v1/statistics/mandatory-fees"
        + "?monthFrom=" + month + "&monthTo=" + month + "&feeCode=SERVICE_FEE", JsonNode.class);
    assertThat(filtered.getBody().get("items")).hasSize(1);

    // A reversed receipt no longer counts toward net collection.
    assertThat(post("/api/v1/payment-receipts/" + paid + "/reverse", Map.of("reason", "Bounced"))
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode reversed = stats(month);
    assertThat(row(reversed, "SERVICE_FEE").get("netCollected").asLong()).isZero();
    assertThat(row(reversed, "SERVICE_FEE").get("outstanding").asLong()).isEqualTo(serviceDue);

    // A voided charge leaves the amount due; with no ACTIVE charge left the fee type has no row.
    long serviceCharges = row(untouched, "SERVICE_FEE").get("chargeCount").asLong();
    assertThat(post("/api/v1/mandatory-charges/" + billing.serviceChargeId() + "/void",
        Map.of("reason", "Wrong snapshot")).getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode voided = stats(month);
    if (serviceCharges == 1) {
      assertThat(voided.get("items")).hasSize(1);
      assertThat(voided.get("items").get(0).get("feeCode").asText()).isEqualTo("MANAGEMENT_FEE");
    } else {
      assertThat(row(voided, "SERVICE_FEE").get("amountDue").asLong())
          .isEqualTo(serviceDue - billing.serviceAmount());
      assertThat(row(voided, "SERVICE_FEE").get("chargeCount").asLong())
          .isEqualTo(serviceCharges - 1);
    }
  }

  @Test
  void rejectsInvalidMandatoryFilters() {
    for (String query : List.of("monthFrom=2027-01-15", "monthTo=2027-01-15",
        "monthFrom=2027-03-01&monthTo=2027-01-01", "feeCode=PARKING_FEE")) {
      assertThat(http.getForEntity("/api/v1/statistics/mandatory-fees?" + query, JsonNode.class)
          .getStatusCode()).as(query).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }
    assertThat(http.getForEntity("/api/v1/statistics/mandatory-fees?monthFrom=nonsense",
        JsonNode.class).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    JsonNode empty = http.getForEntity("/api/v1/statistics/mandatory-fees?monthFrom=1990-01-01"
        + "&monthTo=1990-01-01", JsonNode.class).getBody();
    assertThat(empty.get("items")).isEmpty();
    assertThat(empty.get("totals").get("amountDue").asLong()).isZero();
    assertThat(empty.get("totals").get("collectionRate").isNull()).isTrue();
  }

  @Test
  void contributionStatisticsCountNonReversedReceiptsInTheRequestedRange() {
    UUID campaign = fixture().campaign("IT Stats Fund", TODAY.minusDays(20), TODAY.plusDays(5), true);
    UUID idle = fixture().campaign("IT Stats Idle", TODAY.minusDays(20), TODAY.plusDays(5), true);
    UUID household = fixture().household(TODAY.minusDays(60));

    contribution(campaign, household, 100000, TODAY.minusDays(10));
    String second = contribution(campaign, household, 250000, TODAY.minusDays(2)).get("id").asText();
    contribution(campaign, household, 40000, TODAY.minusDays(1));

    JsonNode all = contributionStats("campaignId=" + campaign);
    assertThat(all.get("items")).hasSize(1);
    assertThat(all.get("items").get(0).get("netAmount").asLong()).isEqualTo(390000);
    assertThat(all.get("items").get(0).get("receiptCount").asLong()).isEqualTo(3);
    assertThat(all.get("items").get(0).get("targetAmount").asLong()).isEqualTo(1000000);
    assertThat(all.get("totalNetAmount").asLong()).isEqualTo(390000);

    JsonNode recent = contributionStats("campaignId=" + campaign + "&paidFrom="
        + TODAY.minusDays(2) + "&paidTo=" + TODAY.minusDays(1));
    assertThat(recent.get("items").get(0).get("netAmount").asLong()).isEqualTo(290000);
    assertThat(recent.get("items").get(0).get("receiptCount").asLong()).isEqualTo(2);

    assertThat(post("/api/v1/contribution-receipts/" + second + "/reverse",
        Map.of("reason", "Duplicate")).getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode afterReversal = contributionStats("campaignId=" + campaign);
    assertThat(afterReversal.get("items").get(0).get("netAmount").asLong()).isEqualTo(140000);
    assertThat(afterReversal.get("items").get(0).get("receiptCount").asLong()).isEqualTo(2);

    // A campaign without receipts is still listed, with zero.
    JsonNode none = contributionStats("campaignId=" + idle);
    assertThat(none.get("items").get(0).get("netAmount").asLong()).isZero();
    assertThat(none.get("items").get(0).get("receiptCount").asLong()).isZero();

    assertThat(http.getForEntity("/api/v1/statistics/contributions?paidFrom=" + TODAY
        + "&paidTo=" + TODAY.minusDays(1), JsonNode.class).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  private JsonNode stats(LocalDate month) {
    ResponseEntity<JsonNode> response = http.getForEntity("/api/v1/statistics/mandatory-fees"
        + "?monthFrom=" + month + "&monthTo=" + month, JsonNode.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private JsonNode row(JsonNode stats, String feeCode) {
    for (JsonNode item : stats.get("items")) {
      if (feeCode.equals(item.get("feeCode").asText())) return item;
    }
    throw new AssertionError("No " + feeCode + " row");
  }

  private JsonNode contributionStats(String query) {
    ResponseEntity<JsonNode> response = http.getForEntity(
        "/api/v1/statistics/contributions?" + query, JsonNode.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private JsonNode payment(UUID charge, long amount) {
    Map<String, Object> line = new LinkedHashMap<>();
    line.put("mandatoryChargeId", charge.toString());
    line.put("amount", amount);
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("totalAmount", amount);
    body.put("paymentMethod", "CASH");
    body.put("payerName", "IT Stats Payer");
    body.put("allocations", List.of(line));
    ResponseEntity<JsonNode> response = post("/api/v1/payment-receipts", body);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    return response.getBody();
  }

  private JsonNode contribution(UUID campaign, UUID household, long amount, LocalDate paidOn) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("campaignId", campaign.toString());
    body.put("householdId", household.toString());
    body.put("amount", amount);
    body.put("paymentMethod", "BANK_TRANSFER");
    body.put("payerName", "IT Stats Donor");
    body.put("paidAt", paidOn.atTime(12, 0).atZone(CollectionFixture.BUILDING_ZONE)
        .toInstant().toString());
    ResponseEntity<JsonNode> response = post("/api/v1/contribution-receipts", body);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    return response.getBody();
  }

  private ResponseEntity<JsonNode> post(String path, Object body) {
    return http.exchange(path, HttpMethod.POST, new HttpEntity<>(body), JsonNode.class);
  }
}
