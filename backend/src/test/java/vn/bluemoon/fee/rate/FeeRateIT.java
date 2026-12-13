package vn.bluemoon.fee.rate;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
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

/** Real HTTP and PostgreSQL 18; every row created here is deleted afterwards. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class FeeRateIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final List<UUID> created = new ArrayList<>();
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);

  @AfterEach
  void cleanUp() {
    for (UUID id : created) {
      jdbc.update("DELETE FROM fee_rate WHERE id = ?", id);
    }
  }

  @Test
  void createsFiltersAndClosesRatesWithTemporalGuards() {
    UUID closed = create(Map.of(
        "feeCode", "SERVICE_FEE",
        "rateVndPerSquareMeter", 8500,
        "effectiveFrom", month(1),
        "effectiveTo", month(7)));
    assertThat(closed).isNotNull();
    // A6: the audit columns carry the signed-in account instead of staying NULL.
    assertThat(jdbc.queryForObject(
        "SELECT created_by = (SELECT id FROM account WHERE email = 'it-staff@example.invalid') AND updated_by = (SELECT id FROM account WHERE email = 'it-staff@example.invalid') FROM fee_rate WHERE id = ?",
        Boolean.class, closed)).isTrue();

    ResponseEntity<JsonNode> list = http.getForEntity(
        "/api/v1/fee-rates?feeCode=SERVICE_FEE&effectiveMonth=" + month(2)
            + "&sort=effectiveFrom,asc&size=50", JsonNode.class);
    assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(list.getBody().get("items").isArray()).isTrue();
    assertThat(list.getBody().get("page").asInt()).isZero();
    assertThat(list.getBody().get("totalElements").asLong()).isGreaterThanOrEqualTo(1);
    boolean found = false;
    for (JsonNode item : list.getBody().get("items")) {
      if (item.get("id").asText().equals(closed.toString())) {
        found = true;
        assertThat(item.get("feeCode").asText()).isEqualTo("SERVICE_FEE");
        assertThat(item.get("effectiveTo").asText()).isEqualTo(month(7));
      }
    }
    assertThat(found).isTrue();

    assertThat(http.getForEntity("/api/v1/fee-rates/" + closed, JsonNode.class)
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(http.getForEntity("/api/v1/fee-rates/" + UUID.randomUUID(), JsonNode.class)
        .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

    ResponseEntity<JsonNode> alreadyClosed = close(closed, month(8));
    assertThat(alreadyClosed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(alreadyClosed.getBody().get("error").get("code").asText())
        .isEqualTo("FEE_RATE_ALREADY_CLOSED");

    UUID open = create(Map.of(
        "feeCode", "SERVICE_FEE",
        "rateVndPerSquareMeter", 9000,
        "effectiveFrom", month(7)));
    ResponseEntity<JsonNode> closedResponse = close(open, month(10));
    assertThat(closedResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(closedResponse.getBody().get("effectiveTo").asText()).isEqualTo(month(10));

    ResponseEntity<JsonNode> overlap = http.postForEntity("/api/v1/fee-rates",
        Map.of("feeCode", "SERVICE_FEE", "rateVndPerSquareMeter", 9500,
            "effectiveFrom", month(1), "effectiveTo", month(3)), JsonNode.class);
    assertThat(overlap.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(overlap.getBody().get("error").get("code").asText()).isEqualTo("FEE_RATE_OVERLAP");
  }

  @Test
  void rejectsInvalidRatesAndMonthBoundaries() {
    for (Map<String, Object> body : List.of(
        rateBody("SERVICE_FEE", 2499, month(1)),
        rateBody("SERVICE_FEE", 16501, month(1)),
        rateBody("MANAGEMENT_FEE", 6999, month(1)),
        rateBody("SERVICE_FEE", 8500, year + "-01-15"),
        rateBody("PARKING_FEE", 8500, month(1)))) {
      ResponseEntity<JsonNode> response = http.postForEntity("/api/v1/fee-rates", body, JsonNode.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
      assertThat(response.getBody().get("error").get("code").asText()).isEqualTo("VALIDATION_FAILED");
    }

    ResponseEntity<JsonNode> badSort = http.getForEntity(
        "/api/v1/fee-rates?sort=createdBy,asc", JsonNode.class);
    assertThat(badSort.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    ResponseEntity<JsonNode> badSize = http.getForEntity("/api/v1/fee-rates?size=101", JsonNode.class);
    assertThat(badSize.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  private UUID create(Map<String, Object> body) {
    ResponseEntity<JsonNode> response = http.postForEntity("/api/v1/fee-rates", body, JsonNode.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    UUID id = UUID.fromString(response.getBody().get("id").asText());
    created.add(id);
    return id;
  }

  private ResponseEntity<JsonNode> close(UUID id, String effectiveTo) {
    return http.postForEntity("/api/v1/fee-rates/" + id + "/close",
        Map.of("effectiveTo", effectiveTo), JsonNode.class);
  }

  private Map<String, Object> rateBody(String code, long rate, String from) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("feeCode", code);
    body.put("rateVndPerSquareMeter", rate);
    body.put("effectiveFrom", from);
    return body;
  }

  private String month(int month) {
    return LocalDate.of(year, month, 1).toString();
  }
}
