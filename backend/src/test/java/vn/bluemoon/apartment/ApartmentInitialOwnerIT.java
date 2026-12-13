package vn.bluemoon.apartment;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** The first owner of a new apartment, entered through the API, and the audit actor of lane B/C writes. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class ApartmentInitialOwnerIT {
  private static final String STAFF = "(SELECT id FROM account WHERE email = 'it-staff@example.invalid')";
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
  private final List<UUID> apartments = new ArrayList<>();
  private final List<UUID> people = new ArrayList<>();

  @AfterEach
  void cleanUp() {
    for (UUID id : apartments) {
      jdbc.update("DELETE FROM apartment_ownership WHERE apartment_id = ?", id);
      jdbc.update("DELETE FROM apartment WHERE id = ?", id);
    }
    for (UUID id : people) jdbc.update("DELETE FROM person WHERE id = ?", id);
  }

  @Test
  void givesANewApartmentItsFirstOwnerOnceAndRecordsTheActor() {
    UUID apartment = apartment();
    UUID owner = person(true);
    assertThat(http.getForEntity("/api/v1/apartments/" + apartment + "/ownership-history", JsonNode.class)
        .getBody()).isEmpty();

    ResponseEntity<JsonNode> first = assign(apartment, owner, today.minusDays(30));
    assertThat(first.getStatusCode().value()).as(first.toString()).isEqualTo(201);
    assertThat(first.getBody().get("ownerId").asText()).isEqualTo(owner.toString());
    assertThat(first.getBody().get("startDate").asText()).isEqualTo(today.minusDays(30).toString());
    assertThat(http.getForEntity("/api/v1/apartments/" + apartment, JsonNode.class)
        .getBody().get("currentOwner").get("id").asText()).isEqualTo(owner.toString());

    assertThat(jdbc.queryForObject(
        "SELECT created_by = " + STAFF + " FROM apartment_ownership WHERE apartment_id = ?",
        Boolean.class, apartment)).isTrue();
    assertThat(jdbc.queryForObject(
        "SELECT created_by = " + STAFF + " AND updated_by = " + STAFF + " FROM apartment WHERE id = ?",
        Boolean.class, apartment)).isTrue();
    assertThat(jdbc.queryForObject(
        "SELECT created_by = " + STAFF + " FROM person WHERE id = ?", Boolean.class, owner)).isTrue();

    // A second assignment must use the owner transfer instead.
    ResponseEntity<JsonNode> again = assign(apartment, person(true), today);
    assertThat(again.getStatusCode().value()).isEqualTo(409);
  }

  @Test
  void rejectsIneligibleOwnersFutureDatesRetiredApartmentsAndUnknownIds() {
    UUID apartment = apartment();
    assertThat(assign(apartment, person(false), today).getStatusCode().value()).isEqualTo(422);
    assertThat(assign(apartment, person(true), today.plusDays(1)).getStatusCode().value()).isEqualTo(422);
    assertThat(assign(apartment, UUID.randomUUID(), today).getStatusCode().value()).isEqualTo(404);
    assertThat(assign(UUID.randomUUID(), person(true), today).getStatusCode().value()).isEqualTo(404);

    UUID retired = apartment();
    jdbc.update("UPDATE apartment SET retired_at = NOW() WHERE id = ?", retired);
    assertThat(assign(retired, person(true), today).getStatusCode().value()).isEqualTo(409);

    // One person cannot own two apartments over the same period.
    UUID owner = person(true);
    assertThat(assign(apartment, owner, today.minusDays(5)).getStatusCode().value()).isEqualTo(201);
    UUID other = apartment();
    assertThat(assign(other, owner, today.minusDays(2)).getStatusCode().value()).isEqualTo(409);
  }

  private ResponseEntity<JsonNode> assign(UUID apartment, UUID owner, LocalDate start) {
    return http.postForEntity("/api/v1/apartments/" + apartment + "/initial-owner",
        Map.of("ownerId", owner, "startDate", start.toString()), JsonNode.class);
  }

  private UUID apartment() {
    String code = "IO" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase(Locale.ROOT);
    ResponseEntity<JsonNode> response = http.postForEntity("/api/v1/apartments",
        Map.of("code", code, "floor", 3, "areaSquareMeters", 55), JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    UUID id = UUID.fromString(response.getBody().get("id").asText());
    apartments.add(id);
    return id;
  }

  private UUID person(boolean complete) {
    String token = UUID.randomUUID().toString().replace("-", "");
    String nationalId = String.format(Locale.ROOT, "%012d",
        Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 1_000_000_000_000L));
    Map<String, Object> body = complete
        ? Map.of("fullName", "IO Owner", "email", "io-" + token + "@example.invalid", "nationalId", nationalId)
        : Map.of("fullName", "IO Light");
    ResponseEntity<JsonNode> response = http.postForEntity("/api/v1/people", body, JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    UUID id = UUID.fromString(response.getBody().get("id").asText());
    people.add(id);
    return id;
  }
}
