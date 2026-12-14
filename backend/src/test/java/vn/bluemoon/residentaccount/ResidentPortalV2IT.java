package vn.bluemoon.residentaccount;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.auth.JwtService;
import vn.bluemoon.testsupport.StaffBearerTestConfig;
import vn.bluemoon.testsupport.V2Fixture;
import vn.bluemoon.testsupport.V2Fixture.Home;

/** FR-V2-011: the household representative sees only the household's parking and utility charges. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class ResidentPortalV2IT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  @Autowired JwtService jwt;
  private V2Fixture fixture;
  private final List<UUID> residentAccounts = new java.util.ArrayList<>();
  private final List<UUID> households = new java.util.ArrayList<>();
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);
  private final LocalDate since = LocalDate.now().minusDays(90);

  private V2Fixture f() {
    if (fixture == null) fixture = new V2Fixture(jdbc, http);
    return fixture;
  }

  @AfterEach
  void cleanUp() {
    for (UUID id : residentAccounts) {
      jdbc.update("DELETE FROM resident_refresh_session WHERE resident_account_id = ?", id);
      jdbc.update("DELETE FROM resident_account WHERE id = ?", id);
    }
    for (UUID household : households) {
      jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", household);
      jdbc.update("DELETE FROM household_membership WHERE household_id = ?", household);
    }
    if (fixture != null) fixture.cleanUp();
  }

  private String residentBearer(Home home) {
    UUID head = f().person("Portal Head");
    String email = "portal-" + UUID.randomUUID() + "@example.invalid";
    jdbc.update("UPDATE person SET email = ? WHERE id = ?", email, head);
    jdbc.update("INSERT INTO household_membership (household_id, person_id, valid_period) "
        + "VALUES (?, ?, daterange(CAST(? AS date), NULL, '[)'))", home.householdId(), head, since);
    UUID term = jdbc.queryForObject("INSERT INTO household_head_term (household_id, person_id, valid_period) "
        + "VALUES (?, ?, daterange(CAST(? AS date), NULL, '[)')) RETURNING id", UUID.class,
        home.householdId(), head, since);
    households.add(home.householdId());
    UUID staff = f().staffAccount();
    UUID account = jdbc.queryForObject("""
        INSERT INTO resident_account (household_id, head_term_id, representative_person_id, email,
          password_hash, status, activated_at, created_by, updated_by)
        VALUES (?, ?, ?, ?, 'not-a-real-hash', 'ACTIVE', CURRENT_TIMESTAMP, ?, ?) RETURNING id
        """, UUID.class, home.householdId(), term, head, email, staff, staff);
    residentAccounts.add(account);
    UUID family = UUID.randomUUID();
    jdbc.update("""
        INSERT INTO resident_refresh_session (resident_account_id, token_family_id, token_hash, issued_at, expires_at)
        VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + interval '1 day')
        """, account, family, UUID.randomUUID().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    return "Bearer " + jwt.issueResidentAccessToken(account, family, Instant.now());
  }

  private ResponseEntity<JsonNode> portal(String bearer) {
    return resident("/api/v1/resident/portal", bearer);
  }

  private ResponseEntity<JsonNode> charges(String bearer) {
    return resident("/api/v1/resident/charges", bearer);
  }

  private ResponseEntity<JsonNode> resident(String path, String bearer) {
    HttpHeaders headers = new HttpHeaders();
    headers.set(HttpHeaders.AUTHORIZATION, bearer);
    // A plain template: the shared one would overwrite the bearer with a staff token.
    return new TestRestTemplate().exchange(http.getRootUri() + path, HttpMethod.GET,
        new HttpEntity<>(headers), JsonNode.class);
  }

  @Test
  void showsOnlyTheHouseholdsActiveParkingAndUtilityChargesWithNetPayments() {
    LocalDate month = LocalDate.of(year, 1, 1);
    Home mine = f().home(since, true);
    Home other = f().home(since, true);
    String bearer = residentBearer(mine);

    f().register("RA" + year + "1", "MOTORCYCLE", mine.householdId(), LocalDate.now().minusDays(10));
    f().register("RB" + year + "1", "CAR", other.householdId(), LocalDate.now().minusDays(10));
    f().rate("MOTORCYCLE_PARKING", 70_000, month, month.plusMonths(1));
    f().rate("CAR_PARKING", 1_200_000, month, month.plusMonths(1));
    f().cycle(month, month.plusDays(14));
    assertThat(f().post("/api/v1/parking-charges/confirm", Map.of("billingMonth", month.toString())).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);

    String mineElectric = notice(mine, "ELECTRICITY", month, 900_000);
    String mineWater = notice(mine, "WATER", month, 250_000);
    notice(other, "ELECTRICITY", month, 500_000);
    String voidedNotice = f().post("/api/v1/utility-notices", noticeBody(mine, "INTERNET", month, 200_000))
        .getBody().get("id").asText();
    assertThat(f().post("/api/v1/utility-notices/" + voidedNotice + "/void", Map.of("reason", "Cancelled"))
        .getStatusCode()).isEqualTo(HttpStatus.OK);

    String parkingId = f().get("/api/v1/parking-charges?billingMonth=" + month + "&apartmentId=" + mine.apartmentId())
        .getBody().get("items").get(0).get("id").asText();
    JsonNode kept = f().post("/api/v1/payment-receipts", Map.of("totalAmount", 100_000, "paymentMethod", "CASH",
        "payerName", "Head", "allocations", List.of(Map.of("utilityChargeId", mineElectric, "amount", 100_000))))
        .getBody();
    JsonNode reversed = f().post("/api/v1/payment-receipts", Map.of("totalAmount", 70_000, "paymentMethod", "CASH",
        "payerName", "Head", "allocations", List.of(Map.of("parkingChargeId", parkingId, "amount", 70_000))))
        .getBody();
    assertThat(f().post("/api/v1/payment-receipts/" + reversed.get("id").asText() + "/reverse",
        Map.of("reason", "Mistake")).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(kept.get("id").asText()).isNotBlank();
    assertThat(mineWater).isNotBlank();

    ResponseEntity<JsonNode> response = charges(bearer);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode body = response.getBody();
    assertThat(body.get("householdId").asText()).isEqualTo(mine.householdId().toString());

    JsonNode parking = body.get("parkingCharges");
    assertThat(parking).hasSize(1);
    assertThat(parking.get(0).get("chargeFamily").asText()).isEqualTo("PARKING");
    assertThat(parking.get(0).get("plateNumber").asText()).isEqualTo("RA" + year + "1");
    assertThat(parking.get(0).get("vehicleType").asText()).isEqualTo("MOTORCYCLE");
    assertThat(parking.get(0).get("serviceMonth").asText()).isEqualTo(month.toString());
    assertThat(parking.get(0).get("amountDue").asLong()).isEqualTo(70_000);
    assertThat(parking.get(0).get("amountCollected").asLong()).isZero();
    assertThat(parking.get(0).get("outstanding").asLong()).isEqualTo(70_000);
    assertThat(parking.get(0).get("paymentStatus").asText()).isIn("UNPAID", "OVERDUE");
    assertThat(parking.get(0).get("informational").asBoolean()).isTrue();

    JsonNode utility = body.get("utilityCharges");
    assertThat(utility).hasSize(2);
    long due = 0;
    long collected = 0;
    for (JsonNode charge : utility) {
      due += charge.get("amountDue").asLong();
      collected += charge.get("amountCollected").asLong();
      assertThat(charge.get("chargeFamily").asText()).isEqualTo("UTILITY");
      assertThat(charge.get("serviceMonth").asText()).isEqualTo(month.toString());
      assertThat(charge.get("provider").asText()).isNotBlank();
      assertThat(charge.get("informational").asBoolean()).isTrue();
    }
    assertThat(due).isEqualTo(1_150_000);
    assertThat(collected).isEqualTo(100_000);
    assertThat(utility.toString()).contains("PARTIALLY_PAID", "ELECTRICITY", "WATER")
        .doesNotContain("INTERNET");
    // Staff-only snapshots never leak to the resident.
    assertThat(body.toString()).doesNotContain("ownerPersonId", "billingCycleId", "vehicleRegistrationId");

    // The v1.0 portal response is unchanged: it carries no parking or utility sections.
    JsonNode portal = portal(bearer).getBody();
    assertThat(portal.has("mandatoryFees")).isTrue();
    assertThat(portal.has("contributions")).isTrue();
    assertThat(portal.has("parkingCharges")).isFalse();
    assertThat(portal.has("utilityCharges")).isFalse();
    assertThat(portal.get("apartmentCode").asText()).isEqualTo(mine.apartmentCode());
  }

  @Test
  void returnsEmptySectionsWhenNothingHasBeenBilled() {
    Home home = f().home(since, true);
    JsonNode body = charges(residentBearer(home)).getBody();
    assertThat(body.get("parkingCharges")).isEmpty();
    assertThat(body.get("utilityCharges")).isEmpty();
  }

  @Test
  void staffTokensCannotUseThePortalAndResidentsCannotCallStaffRoutes() {
    Home home = f().home(since, true);
    String bearer = residentBearer(home);
    TestRestTemplate plain = new TestRestTemplate();
    HttpHeaders headers = new HttpHeaders();
    headers.set(HttpHeaders.AUTHORIZATION, bearer);
    for (String path : List.of("/api/v1/vehicles", "/api/v1/parking-charges?billingMonth=2100-01-01",
        "/api/v1/utility-notices", "/api/v1/utility-charges", "/api/v1/statistics/parking-fees",
        "/api/v1/statistics/utility-charges", "/api/v1/vehicle-fee-rates")) {
      assertThat(plain.exchange(http.getRootUri() + path, HttpMethod.GET, new HttpEntity<>(headers),
          JsonNode.class).getStatusCode()).as(path).isEqualTo(HttpStatus.FORBIDDEN);
    }
    // The staff template (staff bearer) is rejected by the resident-only routes.
    assertThat(http.getForEntity("/api/v1/resident/portal", JsonNode.class).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(http.getForEntity("/api/v1/resident/charges", JsonNode.class).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(new TestRestTemplate().getForEntity(http.getRootUri() + "/api/v1/resident/charges", JsonNode.class)
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  private Map<String, Object> noticeBody(Home home, String type, LocalDate month, long amount) {
    Map<String, Object> body = new java.util.HashMap<>(Map.of("apartmentId", home.apartmentId(), "utilityType", type,
        "serviceMonth", month.toString(), "provider", "Provider " + type, "amount", amount));
    if (!"INTERNET".equals(type)) {
      body.put("readingFrom", 10);
      body.put("readingTo", 20);
    }
    return body;
  }

  private String notice(Home home, String type, LocalDate month, long amount) {
    ResponseEntity<JsonNode> created = f().post("/api/v1/utility-notices", noticeBody(home, type, month, amount));
    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    return created.getBody().get("utilityChargeId").asText();
  }
}
