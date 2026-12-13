package vn.bluemoon.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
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
 * Fixtures for the E3/E4 integration tests: one owner, one apartment, two rates and a confirmed
 * billing cycle (two charges), plus campaigns and occupied households for contributions. Everything
 * created here is removed by {@link #cleanUp()}, whatever the test did with receipts.
 */
public class CollectionFixture {
  public static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  private final JdbcTemplate jdbc;
  private final TestRestTemplate http;
  private final List<UUID> cycles = new ArrayList<>();
  private final List<UUID> rates = new ArrayList<>();
  private final List<UUID> apartments = new ArrayList<>();
  private final List<UUID> people = new ArrayList<>();
  private final List<UUID> households = new ArrayList<>();
  private final List<UUID> campaigns = new ArrayList<>();

  public CollectionFixture(JdbcTemplate jdbc, TestRestTemplate http) {
    this.jdbc = jdbc;
    this.http = http;
  }

  public record Billing(UUID cycleId, UUID apartmentId, UUID personId, UUID serviceChargeId,
      long serviceAmount, UUID managementChargeId, long managementAmount) {}

  public Billing billing(LocalDate month, BigDecimal area) {
    UUID person = person("Fixture Owner");
    UUID apartment = apartment(area);
    jdbc.update("""
        INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        """, apartment, person, month);
    rate("SERVICE_FEE", 2505, month);
    rate("MANAGEMENT_FEE", 7000, month);

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("month", month.toString());
    body.put("dueDate", month.toString());
    ResponseEntity<JsonNode> confirmed = http.postForEntity("/api/v1/billing-cycles", body,
        JsonNode.class);
    assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    UUID cycleId = UUID.fromString(confirmed.getBody().get("id").asText());
    cycles.add(cycleId);

    ResponseEntity<JsonNode> charges = http.getForEntity(
        "/api/v1/mandatory-charges?billingMonth=" + month + "&size=100", JsonNode.class);
    UUID service = null;
    UUID management = null;
    long serviceAmount = 0;
    long managementAmount = 0;
    for (JsonNode item : charges.getBody().get("items")) {
      if (!item.get("apartmentId").asText().equals(apartment.toString())) continue;
      if ("SERVICE_FEE".equals(item.get("feeCode").asText())) {
        service = UUID.fromString(item.get("id").asText());
        serviceAmount = item.get("amountDue").asLong();
      } else {
        management = UUID.fromString(item.get("id").asText());
        managementAmount = item.get("amountDue").asLong();
      }
    }
    return new Billing(cycleId, apartment, person, service, serviceAmount, management,
        managementAmount);
  }

  public UUID person(String name) {
    UUID id = jdbc.queryForObject(
        "INSERT INTO person (full_name, search_name) VALUES (?, ?) RETURNING id", UUID.class, name,
        name.toLowerCase(Locale.ROOT));
    people.add(id);
    return id;
  }

  public UUID apartment(BigDecimal area) {
    String code = "E3" + UUID.randomUUID().toString().replace("-", "").substring(0, 10)
        .toUpperCase(Locale.ROOT);
    UUID id = jdbc.queryForObject("""
        INSERT INTO apartment (code, floor, area_square_meters) VALUES (?, 1, ?) RETURNING id
        """, UUID.class, code, area);
    apartments.add(id);
    return id;
  }

  public void rate(String code, long rate, LocalDate month) {
    rates.add(jdbc.queryForObject("""
        INSERT INTO fee_rate (fee_code, rate_vnd_per_square_meter, valid_months)
        VALUES (?, ?, daterange(?, NULL, '[)')) RETURNING id
        """, UUID.class, code, rate, month));
  }

  /** A household occupying a new apartment from {@code since}; returns the household id. */
  public UUID household(LocalDate since) {
    UUID apartment = apartment(new BigDecimal("40.00"));
    UUID household = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id",
        UUID.class);
    households.add(household);
    jdbc.update("""
        INSERT INTO household_occupancy (household_id, apartment_id, occupancy_type, valid_period)
        VALUES (?, ?, 'TENANT', daterange(?, NULL, '[)'))
        """, household, apartment, since);
    return household;
  }

  /** Creates a campaign over the given dates through the API and optionally activates it. */
  public UUID campaign(String name, LocalDate start, LocalDate end, boolean activate) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", name);
    body.put("startDate", start.toString());
    body.put("endDate", end.toString());
    body.put("targetAmount", 1_000_000);
    ResponseEntity<JsonNode> created = http.postForEntity("/api/v1/contribution-campaigns", body,
        JsonNode.class);
    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    UUID id = UUID.fromString(created.getBody().get("id").asText());
    campaigns.add(id);
    if (activate) {
      assertThat(http.exchange("/api/v1/contribution-campaigns/" + id + "/activate",
          HttpMethod.POST, new HttpEntity<>(null), JsonNode.class).getStatusCode())
          .isEqualTo(HttpStatus.OK);
    }
    return id;
  }

  public void cleanUp() {
    for (UUID id : campaigns) {
      jdbc.update("""
          DELETE FROM contribution_receipt_reversal WHERE contribution_receipt_id IN
            (SELECT id FROM contribution_receipt WHERE contribution_campaign_id = ?)
          """, id);
      jdbc.update("DELETE FROM contribution_receipt WHERE contribution_campaign_id = ?", id);
      jdbc.update("DELETE FROM contribution_campaign WHERE id = ?", id);
    }
    UUID[] cycleIds = cycles.toArray(UUID[]::new);
    List<UUID> receiptIds = jdbc.queryForList("""
        SELECT DISTINCT pa.payment_receipt_id FROM payment_allocation pa
        JOIN mandatory_charge m ON m.id = pa.mandatory_charge_id
        WHERE m.billing_cycle_id = ANY (?)
        """, UUID.class, (Object) cycleIds);
    for (UUID receipt : receiptIds) {
      jdbc.update("DELETE FROM payment_receipt_reversal WHERE payment_receipt_id = ?", receipt);
      jdbc.update("DELETE FROM payment_allocation WHERE payment_receipt_id = ?", receipt);
      jdbc.update("DELETE FROM payment_receipt WHERE id = ?", receipt);
    }
    for (UUID id : cycles) {
      jdbc.update("DELETE FROM mandatory_charge WHERE billing_cycle_id = ?", id);
      jdbc.update("DELETE FROM billing_cycle WHERE id = ?", id);
    }
    for (UUID id : rates) jdbc.update("DELETE FROM fee_rate WHERE id = ?", id);
    for (UUID id : households) {
      jdbc.update("DELETE FROM household_occupancy WHERE household_id = ?", id);
      jdbc.update("DELETE FROM household WHERE id = ?", id);
    }
    for (UUID id : apartments) {
      jdbc.update("DELETE FROM apartment_ownership WHERE apartment_id = ?", id);
      jdbc.update("DELETE FROM apartment WHERE id = ?", id);
    }
    for (UUID id : people) {
      jdbc.update("UPDATE payment_receipt SET payer_person_id = NULL WHERE payer_person_id = ?", id);
      jdbc.update("DELETE FROM person WHERE id = ?", id);
    }
  }
}
