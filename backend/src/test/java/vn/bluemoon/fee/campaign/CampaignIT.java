package vn.bluemoon.fee.campaign;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

/** Real HTTP and PostgreSQL 18; fixtures and created rows are removed after each case. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class CampaignIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final List<UUID> campaigns = new ArrayList<>();
  private UUID account;
  private UUID person;
  private UUID apartment;
  private UUID household;
  private UUID occupancy;

  @AfterEach
  void cleanUp() {
    for (UUID id : campaigns) {
      jdbc.update("DELETE FROM contribution_receipt WHERE contribution_campaign_id = ?", id);
      jdbc.update("DELETE FROM contribution_campaign WHERE id = ?", id);
    }
    if (occupancy != null) jdbc.update("DELETE FROM household_occupancy WHERE id = ?", occupancy);
    if (household != null) jdbc.update("DELETE FROM household WHERE id = ?", household);
    if (apartment != null) jdbc.update("DELETE FROM apartment WHERE id = ?", apartment);
    if (person != null) jdbc.update("DELETE FROM person WHERE id = ?", person);
    if (account != null) jdbc.update("DELETE FROM account WHERE id = ?", account);
  }

  @Test
  void runsTheDraftActivateCloseLifecycleAndBlocksDraftReplacementWhenActive() {
    UUID id = create("Quỹ vì người nghèo", "DRAFT");
    assertThat(update(id, "Quỹ vì người nghèo 2027").getBody().get("name").asText())
        .isEqualTo("Quỹ vì người nghèo 2027");

    ResponseEntity<JsonNode> active = post("/api/v1/contribution-campaigns/" + id + "/activate");
    assertThat(active.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(active.getBody().get("status").asText()).isEqualTo("ACTIVE");

    ResponseEntity<JsonNode> replaceActive = update(id, "Không được phép");
    assertThat(replaceActive.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(replaceActive.getBody().get("error").get("code").asText())
        .isEqualTo("CAMPAIGN_STATE_CONFLICT");

    ResponseEntity<JsonNode> closed = post("/api/v1/contribution-campaigns/" + id + "/close");
    assertThat(closed.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(closed.getBody().get("status").asText()).isEqualTo("CLOSED");
    assertThat(jdbc.queryForObject(
        "SELECT created_by = (SELECT id FROM account WHERE email = 'it-staff@example.invalid') AND updated_by = (SELECT id FROM account WHERE email = 'it-staff@example.invalid') FROM contribution_campaign WHERE id = ?",
        Boolean.class, id)).isTrue();
    assertThat(post("/api/v1/contribution-campaigns/" + id + "/cancel").getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);

    UUID draft = create("Quỹ tết", "DRAFT");
    ResponseEntity<JsonNode> cancelled = post("/api/v1/contribution-campaigns/" + draft + "/cancel");
    assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(cancelled.getBody().get("status").asText()).isEqualTo("CANCELLED");
  }

  @Test
  void filtersCampaignsAndBlocksCancellationAfterAContribution() {
    UUID id = create("Quỹ vì biển đảo", "DRAFT");
    activate(id);
    insertContribution(id);

    ResponseEntity<JsonNode> blocked = post("/api/v1/contribution-campaigns/" + id + "/cancel");
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(blocked.getBody().get("error").get("code").asText())
        .isEqualTo("CAMPAIGN_HAS_CONTRIBUTIONS");

    ResponseEntity<JsonNode> closed = post("/api/v1/contribution-campaigns/" + id + "/close");
    assertThat(closed.getStatusCode()).isEqualTo(HttpStatus.OK);

    ResponseEntity<JsonNode> list = http.getForEntity(
        "/api/v1/contribution-campaigns?q=biển&status=CLOSED&size=50", JsonNode.class);
    assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(list.getBody().get("items").isArray()).isTrue();
    boolean found = false;
    for (JsonNode item : list.getBody().get("items")) {
      if (item.get("id").asText().equals(id.toString())) found = true;
    }
    assertThat(found).isTrue();

    ResponseEntity<JsonNode> badStatus = http.getForEntity(
        "/api/v1/contribution-campaigns?status=OPEN", JsonNode.class);
    assertThat(badStatus.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<JsonNode> badRange = http.getForEntity(
        "/api/v1/contribution-campaigns?dateFrom=2027-04-01&dateTo=2027-04-01", JsonNode.class);
    assertThat(badRange.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void validatesCampaignPayloads() {
    for (Map<String, Object> body : List.of(
        Map.<String, Object>of("startDate", "2027-01-01", "endDate", "2027-03-31"),
        Map.<String, Object>of("name", "   ", "startDate", "2027-01-01", "endDate", "2027-03-31"),
        Map.<String, Object>of("name", "Quỹ", "startDate", "2027-01-01", "endDate", "2027-03-31", "targetAmount", 0),
        Map.<String, Object>of("name", "Quỹ", "startDate", "2027-01-01", "endDate", "2027-03-31", "suggestedAmount", -1))) {
      assertThat(http.postForEntity("/api/v1/contribution-campaigns", body, JsonNode.class)
          .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }
    assertThat(http.postForEntity("/api/v1/contribution-campaigns",
        Map.<String, Object>of("name", "Quỹ", "startDate", "2027-02-30", "endDate", "2027-03-31"),
        JsonNode.class).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    Map<String, Object> reversed = new LinkedHashMap<>(validBody("Quỹ"));
    reversed.put("startDate", "2027-03-31");
    reversed.put("endDate", "2027-01-01");
    assertThat(http.postForEntity("/api/v1/contribution-campaigns", reversed, JsonNode.class)
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  private UUID create(String name, String expectedStatus) {
    ResponseEntity<JsonNode> response = http.postForEntity(
        "/api/v1/contribution-campaigns", validBody(name), JsonNode.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody().get("status").asText()).isEqualTo(expectedStatus);
    UUID id = UUID.fromString(response.getBody().get("id").asText());
    campaigns.add(id);
    return id;
  }

  private Map<String, Object> validBody(String name) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", name);
    body.put("description", "Ủng hộ hộ khó khăn");
    body.put("startDate", "2027-01-01");
    body.put("endDate", "2027-03-31");
    body.put("targetAmount", 50000000);
    body.put("suggestedAmount", 100000);
    return body;
  }

  private ResponseEntity<JsonNode> update(UUID id, String name) {
    return http.exchange("/api/v1/contribution-campaigns/" + id, HttpMethod.PUT,
        new HttpEntity<>(validBody(name)), JsonNode.class);
  }

  private void activate(UUID id) {
    assertThat(post("/api/v1/contribution-campaigns/" + id + "/activate").getStatusCode())
        .isEqualTo(HttpStatus.OK);
  }

  private ResponseEntity<JsonNode> post(String path) {
    return http.exchange(path, HttpMethod.POST, HttpEntity.EMPTY, JsonNode.class);
  }

  private void insertContribution(UUID campaign) {
    String token = UUID.randomUUID().toString().replace("-", "");
    account = jdbc.queryForObject("""
        INSERT INTO account (email, full_name, password_hash, role, status, activated_at)
        VALUES (?, 'E1 Collector', 'encoded', 'STAFF', 'ACTIVE', CURRENT_TIMESTAMP)
        RETURNING id
        """, UUID.class, "e1-" + token + "@example.invalid");
    person = jdbc.queryForObject(
        "INSERT INTO person (full_name, search_name) VALUES ('E1 Payer', 'e1 payer') RETURNING id",
        UUID.class);
    apartment = jdbc.queryForObject(
        "INSERT INTO apartment (code, floor, area_square_meters) VALUES (?, 1, 70) RETURNING id",
        UUID.class, "E1" + token.substring(0, 12).toUpperCase(java.util.Locale.ROOT));
    household = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    occupancy = jdbc.queryForObject("""
        INSERT INTO household_occupancy (household_id, apartment_id, occupancy_type, valid_period)
        VALUES (?, ?, 'TENANT', daterange('2027-01-01', '2027-04-01', '[)'))
        RETURNING id
        """, UUID.class, household, apartment);
    jdbc.update("""
        INSERT INTO contribution_receipt
          (contribution_campaign_id, household_occupancy_id, amount, paid_at, payment_method,
           payer_name, collected_by)
        VALUES (?, ?, 50000, CURRENT_TIMESTAMP, 'CASH', 'E1 Payer', ?)
        """, campaign, occupancy, account);
  }
}
