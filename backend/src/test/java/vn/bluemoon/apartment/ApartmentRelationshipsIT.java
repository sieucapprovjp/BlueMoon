package vn.bluemoon.apartment;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** Real HTTP/PostgreSQL tests. Household fixtures bridge the pending C3 workflow. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class ApartmentRelationshipsIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;

  private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
  private final LocalDate initialDate = today.minusDays(90);
  private final List<UUID> apartments = new ArrayList<>();
  private final List<UUID> people = new ArrayList<>();
  private final List<UUID> households = new ArrayList<>();
  private UUID apartment;
  private UUID owner;
  private UUID nextOwner;
  private UUID guest;
  private UUID household;

  @BeforeEach
  void setUp() {
    owner = person();
    nextOwner = person();
    guest = person();
    apartment = apartment(owner);
    household = household(owner);
  }

  @AfterEach
  void cleanUp() {
    for (UUID id : households) {
      jdbc.update("DELETE FROM temporary_residence WHERE household_id = ?", id);
      jdbc.update("DELETE FROM temporary_absence WHERE household_id = ?", id);
      jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", id);
      jdbc.update("DELETE FROM household_membership WHERE household_id = ?", id);
      jdbc.update("DELETE FROM household_occupancy WHERE household_id = ?", id);
      jdbc.update("DELETE FROM household WHERE id = ?", id);
    }
    for (UUID id : apartments) {
      jdbc.update("DELETE FROM apartment_ownership WHERE apartment_id = ?", id);
      jdbc.update("DELETE FROM apartment WHERE id = ?", id);
    }
    for (UUID id : people) {
      jdbc.update("DELETE FROM person WHERE id = ?", id);
    }
  }

  @Test
  void transferClosesAndInsertsAdjacentPeriodsAndPreservesOccupancy() {
    JsonNode occupied = occupancy(apartment, household, "OWNER_OCCUPIED", initialDate).getBody();
    var response = transfer(apartment, nextOwner, today);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    assertThat(response.getBody().path("ownerId").asText()).isEqualTo(nextOwner.toString());
    assertThat(response.getBody().path("startDate").asText()).isEqualTo(today.toString());
    assertThat(response.getBody().has("endDate")).isFalse();
    JsonNode history = get(apartment, "/ownership-history");
    assertThat(history.size()).isEqualTo(2);
    assertThat(history.get(0).path("ownerId").asText()).isEqualTo(nextOwner.toString());
    assertThat(history.get(1).path("ownerId").asText()).isEqualTo(owner.toString());
    assertThat(history.get(1).path("endDate").asText())
        .isEqualTo(history.get(0).path("startDate").asText());
    assertThat(jdbc.queryForObject("""
        SELECT count(*) FROM apartment_ownership
        WHERE apartment_id = ? AND valid_period @> CAST(? AS date)
        """, Integer.class, apartment, today)).isEqualTo(1);
    JsonNode detail = get(apartment, "");
    assertThat(detail.path("currentOwner").path("id").asText()).isEqualTo(nextOwner.toString());
    assertThat(detail.path("occupancyStatus").asText()).isEqualTo("OWNER_OCCUPIED");
    assertThat(detail.path("currentHousehold").path("occupancyId").asText())
        .isEqualTo(occupied.path("id").asText());
  }

  @Test
  void conflictingInsertRollsBackTheClosedOwnershipPeriod() {
    apartment(nextOwner);
    error(transfer(apartment, nextOwner, today), 409, "DATA_CONFLICT");
    JsonNode history = get(apartment, "/ownership-history");
    assertThat(history.size()).isEqualTo(1);
    assertThat(history.get(0).path("ownerId").asText()).isEqualTo(owner.toString());
    assertThat(history.get(0).has("endDate")).isFalse();
    assertThat(get(apartment, "").path("currentOwner").path("id").asText())
        .isEqualTo(owner.toString());
  }

  @Test
  void transferRejectsMissingOwnerContactOrIdentityAndRetainsHistory() {
    jdbc.update("UPDATE person SET email = NULL WHERE id = ?", nextOwner);
    error(transfer(apartment, nextOwner, today), 422, "VALIDATION_FAILED");
    jdbc.update("UPDATE person SET email = 'owner@example.invalid', national_id = NULL WHERE id = ?", nextOwner);
    error(transfer(apartment, nextOwner, today), 422, "VALIDATION_FAILED");
    assertThat(get(apartment, "/ownership-history").size()).isEqualTo(1);
  }

  @Test
  void transferRejectsInvalidDatesSameOwnerAndMissingReferences() {
    error(transfer(apartment, nextOwner, initialDate), 422, "VALIDATION_FAILED");
    error(transfer(apartment, nextOwner, initialDate.minusDays(1)), 422, "VALIDATION_FAILED");
    error(transfer(apartment, owner, today), 409, "DATA_CONFLICT");
    error(transfer(apartment, UUID.randomUUID(), today), 404, "RESOURCE_NOT_FOUND");
    error(transfer(UUID.randomUUID(), nextOwner, today), 404, "RESOURCE_NOT_FOUND");
    error(http.postForEntity(path(apartment, "/owner-transfer"),
        Map.of("newOwnerId", nextOwner, "effectiveDate", "invalid-date"), JsonNode.class),
        400, "MALFORMED_REQUEST");
  }

  @Test
  void retiredApartmentRejectsTransferAndOccupancy() {
    jdbc.update("UPDATE apartment SET retired_at = NOW() WHERE id = ?", apartment);
    error(transfer(apartment, nextOwner, today), 409, "DATA_CONFLICT");
    error(occupancy(apartment, household, "TENANT", initialDate), 409, "DATA_CONFLICT");
    assertThat(get(apartment, "/ownership-history").size()).isEqualTo(1);
  }

  @Test
  void simultaneousAssignmentsOfOneOwnerToDifferentApartmentsHaveOneWinner() throws Exception {
    UUID other = apartment(guest);
    var responses = together(() -> transfer(apartment, nextOwner, today),
        () -> transfer(other, nextOwner, today));
    assertThat(responses.stream().map(r -> r.getStatusCode().value()).toList())
        .containsExactlyInAnyOrder(201, 409);
    assertThat(jdbc.queryForObject("""
        SELECT count(*) FROM apartment_ownership
        WHERE owner_person_id = ? AND valid_period @> CAST(? AS date)
        """, Integer.class, nextOwner, today)).isEqualTo(1);
    for (UUID id : List.of(apartment, other)) {
      assertThat(jdbc.queryForObject("""
          SELECT count(*) FROM apartment_ownership
          WHERE apartment_id = ? AND valid_period @> CAST(? AS date)
          """, Integer.class, id, today)).isEqualTo(1);
    }
  }

  @Test
  void simultaneousTransfersOnOneApartmentCannotCloseTheSamePeriodTwice() throws Exception {
    var responses = together(() -> transfer(apartment, nextOwner, today),
        () -> transfer(apartment, guest, today));
    assertThat(responses.stream().filter(r -> r.getStatusCode().value() == 201)).hasSize(1);
    assertThat(responses.stream().filter(r -> r.getStatusCode().value() != 201)
        .map(r -> r.getStatusCode().value()).toList()).allMatch(status -> status == 409 || status == 422);
    JsonNode history = get(apartment, "/ownership-history");
    assertThat(history.size()).isEqualTo(2);
    assertThat(history.get(1).path("endDate").asText())
        .isEqualTo(history.get(0).path("startDate").asText());
    assertThat(jdbc.queryForObject("""
        SELECT count(*) FROM apartment_ownership
        WHERE apartment_id = ? AND valid_period @> CAST(? AS date)
        """, Integer.class, apartment, today)).isEqualTo(1);
  }

  @Test
  void transferValidatesUuidAndRequiredFields() {
    error(http.postForEntity(path(apartment, "/owner-transfer"),
        Map.of("newOwnerId", "invalid-id", "effectiveDate", today.toString()), JsonNode.class),
        400, "MALFORMED_REQUEST");
    error(http.postForEntity(path(apartment, "/owner-transfer"),
        Map.of("newOwnerId", nextOwner), JsonNode.class), 422, "VALIDATION_FAILED");
    error(http.postForEntity(path(apartment, "/owner-transfer"),
        Map.of("effectiveDate", today.toString()), JsonNode.class), 422, "VALIDATION_FAILED");
    error(http.postForEntity(path(apartment, "/owner-transfer"),
        Map.of("newOwnerId", nextOwner, "effectiveDate", "2026-02-30"), JsonNode.class),
        400, "MALFORMED_REQUEST");
  }

  @Test
  void ownerOccupiedUsesTheOwnerAndMembershipAtTheRequestedStartDate() {
    assertThat(transfer(apartment, nextOwner, today).getStatusCode().value()).isEqualTo(201);
    var response = occupancy(apartment, household, "OWNER_OCCUPIED", today.minusDays(1));
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    assertThat(get(apartment, "").path("occupancyStatus").asText()).isEqualTo("OWNER_OCCUPIED");
  }

  @Test
  void ownerOccupiedRequiresMembershipOnTheStartDate() {
    jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", household);
    jdbc.update("UPDATE household_membership SET valid_period = daterange(?, NULL, '[)') WHERE household_id = ?",
        today, household);
    error(occupancy(apartment, household, "OWNER_OCCUPIED", today.minusDays(1)), 422, "VALIDATION_FAILED");
    var accepted = occupancy(apartment, household, "OWNER_OCCUPIED", today);
    assertThat(accepted.getStatusCode().value()).as(accepted.toString()).isEqualTo(201);
  }

  @Test
  void tenantOccupancyDoesNotRequireTheOwnerToBelongToTheHousehold() {
    UUID tenantHousehold = household(guest);
    error(occupancy(apartment, tenantHousehold, "OWNER_OCCUPIED", initialDate),
        422, "VALIDATION_FAILED");
    var response = occupancy(apartment, tenantHousehold, "TENANT", initialDate);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    JsonNode detail = get(apartment, "");
    assertThat(detail.path("occupancyStatus").asText()).isEqualTo("TENANT");
    assertThat(detail.path("currentHousehold").path("id").asText()).isEqualTo(tenantHousehold.toString());
    assertThat(detail.path("currentHousehold").path("occupancyStartDate").asText())
        .isEqualTo(initialDate.toString());
    assertThat(detail.path("currentOwner").path("id").asText()).isEqualTo(owner.toString());
  }

  @Test
  void listFiltersUseCurrentRelationshipsAndEndingRestoresVacancyWithoutDeletingHistory() {
    JsonNode record = occupancy(apartment, household, "OWNER_OCCUPIED", initialDate).getBody();
    assertThat(filtered("&ownerId=" + owner).path("items").size()).isEqualTo(1);
    assertThat(filtered("&householdId=" + household).path("items").size()).isEqualTo(1);
    assertThat(filtered("&ownerId=" + nextOwner).path("items").size()).isZero();
    assertThat(filtered("&ownerId=" + owner + "&householdId=" + household).path("items").size()).isEqualTo(1);

    var ended = end(apartment, record, today);
    assertThat(ended.getStatusCode().value()).as(ended.toString()).isEqualTo(200);
    assertThat(ended.getBody().path("endDate").asText()).isEqualTo(today.toString());
    JsonNode detail = get(apartment, "");
    assertThat(detail.path("occupancyStatus").asText()).isEqualTo("VACANT");
    assertThat(detail.has("currentHousehold")).isFalse();
    assertThat(detail.path("currentOwner").path("id").asText()).isEqualTo(owner.toString());
    assertThat(filtered("&householdId=" + household).path("items").size()).isZero();
    assertThat(filtered("&ownerId=" + owner).path("items").size()).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM household_occupancy WHERE apartment_id = ?",
        Integer.class, apartment)).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT upper(valid_period) FROM household_occupancy WHERE id = ?",
        LocalDate.class, UUID.fromString(record.path("id").asText()))).isEqualTo(today);
  }

  @Test
  void occupancyValidatesMissingReferencesClosedHouseholdsAndRequestShape() {
    error(occupancy(apartment, UUID.randomUUID(), "TENANT", initialDate), 404, "RESOURCE_NOT_FOUND");
    error(occupancy(UUID.randomUUID(), household, "TENANT", initialDate), 404, "RESOURCE_NOT_FOUND");
    error(occupancy(apartment, household, "VACANT", initialDate), 422, "VALIDATION_FAILED");
    error(http.postForEntity(path(apartment, "/occupancy"),
        Map.of("householdId", household, "occupancyType", "TENANT"), JsonNode.class),
        422, "VALIDATION_FAILED");
    error(http.postForEntity(path(apartment, "/occupancy"),
        Map.of("householdId", "invalid-id", "occupancyType", "TENANT", "startDate", today.toString()),
        JsonNode.class), 400, "MALFORMED_REQUEST");
    jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", household);
    jdbc.update("DELETE FROM household_membership WHERE household_id = ?", household);
    jdbc.update("UPDATE household SET closed_at = NOW(), close_reason = 'Test closure' WHERE id = ?", household);
    error(occupancy(apartment, household, "TENANT", initialDate), 409, "DATA_CONFLICT");
  }

  @Test
  void futureEndingRemainsOccupiedUntilTheExclusiveEndDate() {
    JsonNode record = occupancy(apartment, household, "OWNER_OCCUPIED", initialDate).getBody();
    assertThat(end(apartment, record, today.plusDays(1)).getStatusCode().value()).isEqualTo(200);
    assertThat(get(apartment, "").path("occupancyStatus").asText()).isEqualTo("OWNER_OCCUPIED");
  }

  @Test
  void overlappingApartmentAndHouseholdOccupancyAreRejected() {
    UUID other = apartment(nextOwner);
    UUID otherHousehold = household(guest);
    assertThat(occupancy(apartment, household, "OWNER_OCCUPIED", initialDate).getStatusCode().value())
        .isEqualTo(201);
    error(occupancy(apartment, otherHousehold, "TENANT", today), 409, "DATA_CONFLICT");
    error(occupancy(other, household, "TENANT", today), 409, "DATA_CONFLICT");
  }

  @Test
  void concurrentOccupanciesForOneHouseholdHaveOneWinner() throws Exception {
    UUID other = apartment(nextOwner);
    var responses = together(() -> occupancy(apartment, household, "TENANT", initialDate),
        () -> occupancy(other, household, "TENANT", initialDate));
    assertThat(responses.stream().map(r -> r.getStatusCode().value()).toList())
        .containsExactlyInAnyOrder(201, 409);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM household_occupancy WHERE household_id = ?",
        Integer.class, household)).isEqualTo(1);
  }

  @Test
  void endingChecksApartmentScopeDatesAndAlreadyClosedState() {
    JsonNode record = occupancy(apartment, household, "OWNER_OCCUPIED", initialDate).getBody();
    UUID other = apartment(nextOwner);
    error(end(other, record, today), 404, "RESOURCE_NOT_FOUND");
    error(end(apartment, record, initialDate), 422, "VALIDATION_FAILED");
    error(end(apartment, record, initialDate.minusDays(1)), 422, "VALIDATION_FAILED");
    assertThat(end(apartment, record, today).getStatusCode().value()).isEqualTo(200);
    error(end(apartment, record, today.plusDays(1)), 409, "DATA_CONFLICT");
  }

  @Test
  void endingCannotRemoveCoverageOfAnExistingTemporaryResidence() {
    JsonNode record = occupancy(apartment, household, "OWNER_OCCUPIED", initialDate).getBody();
    jdbc.update("""
        INSERT INTO temporary_residence(household_id, apartment_id, person_id, start_date,
          expected_end_date, previous_location, reason, status)
        VALUES (?, ?, ?, ?, ?, 'Hanoi', 'Family visit', 'REGISTERED')
        """, household, apartment, guest, today.minusDays(2), today.plusDays(5));
    error(end(apartment, record, today), 409, "DATA_CONFLICT");
    assertThat(jdbc.queryForObject("SELECT upper_inf(valid_period) FROM household_occupancy WHERE id = ?",
        Boolean.class, UUID.fromString(record.path("id").asText()))).isTrue();
    assertThat(get(apartment, "").path("occupancyStatus").asText()).isEqualTo("OWNER_OCCUPIED");
  }

  @Test
  void endedPeriodCanBeFollowedByAnAdjacentOccupancy() {
    JsonNode record = occupancy(apartment, household, "OWNER_OCCUPIED", initialDate).getBody();
    assertThat(end(apartment, record, today).getStatusCode().value()).isEqualTo(200);
    var next = occupancy(apartment, household, "TENANT", today);
    assertThat(next.getStatusCode().value()).as(next.toString()).isEqualTo(201);
    assertThat(get(apartment, "").path("occupancyStatus").asText()).isEqualTo("TENANT");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM household_occupancy WHERE apartment_id = ?",
        Integer.class, apartment)).isEqualTo(2);
  }

  @Test
  void ownerContactAndArchiveMutationsCannotBreakAnActiveOwnership() {
    var request = Map.of("fullName", "B2 Owner", "nationalId",
        jdbc.queryForObject("SELECT national_id FROM person WHERE id = ?", String.class, owner));
    var removedEmail = http.exchange("/api/v1/people/" + owner, HttpMethod.PATCH,
        new HttpEntity<>(request), JsonNode.class);
    error(removedEmail, 422, "VALIDATION_FAILED");
    error(http.postForEntity("/api/v1/people/" + owner + "/archive", null, JsonNode.class),
        409, "DATA_CONFLICT");
    assertThat(jdbc.queryForObject("SELECT email FROM person WHERE id = ?", String.class, owner)).isNotBlank();
  }

  @Test
  void retirementCannotRacePastExistingOwnershipOrOccupancy() {
    error(http.postForEntity(path(apartment, "/retire"), null, JsonNode.class), 409, "DATA_CONFLICT");
  }

  private UUID person() {
    String token = UUID.randomUUID().toString().replace("-", "");
    String nationalId = String.format("%012d",
        Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 1_000_000_000_000L));
    UUID id = jdbc.queryForObject("""
        INSERT INTO person(full_name, search_name, email, national_id)
        VALUES ('B2 Person', 'b2 person', ?, ?) RETURNING id
        """, UUID.class, "b2-" + token + "@example.invalid", nationalId);
    people.add(id);
    return id;
  }

  private UUID apartment(UUID initialOwner) {
    String code = "B2" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase(java.util.Locale.ROOT);
    UUID id = jdbc.queryForObject("""
        INSERT INTO apartment(code, floor, area_square_meters) VALUES (?, 1, 70) RETURNING id
        """, UUID.class, code);
    apartments.add(id);
    jdbc.update("""
        INSERT INTO apartment_ownership(apartment_id, owner_person_id, valid_period)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        """, id, initialOwner, initialDate);
    return id;
  }

  private UUID household(UUID head) {
    UUID id = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    households.add(id);
    jdbc.update("""
        INSERT INTO household_membership(household_id, person_id, valid_period)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        """, id, head, initialDate);
    jdbc.update("""
        INSERT INTO household_head_term(household_id, person_id, valid_period)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        """, id, head, initialDate);
    return id;
  }

  private String path(UUID id, String suffix) {
    return "/api/v1/apartments/" + id + suffix;
  }

  private ResponseEntity<JsonNode> transfer(UUID id, UUID newOwner, LocalDate date) {
    return http.postForEntity(path(id, "/owner-transfer"),
        Map.of("newOwnerId", newOwner, "effectiveDate", date.toString()), JsonNode.class);
  }

  private ResponseEntity<JsonNode> occupancy(UUID id, UUID assignedHousehold, String type, LocalDate date) {
    return http.postForEntity(path(id, "/occupancy"),
        Map.of("householdId", assignedHousehold, "occupancyType", type, "startDate", date.toString()),
        JsonNode.class);
  }

  private ResponseEntity<JsonNode> end(UUID id, JsonNode record, LocalDate date) {
    return http.postForEntity(path(id, "/occupancy/" + record.path("id").asText() + "/end"),
        Map.of("endDate", date.toString()), JsonNode.class);
  }

  private JsonNode get(UUID id, String suffix) {
    var response = http.getForEntity(path(id, suffix), JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(200);
    return response.getBody();
  }

  private JsonNode filtered(String query) {
    var response = http.getForEntity("/api/v1/apartments?code="
        + jdbc.queryForObject("SELECT code FROM apartment WHERE id = ?", String.class, apartment)
        + query, JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(200);
    return response.getBody();
  }

  private void error(ResponseEntity<JsonNode> response, int status, String code) {
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(status);
    assertThat(response.getBody().path("error").path("code").asText()).isEqualTo(code);
  }

  private List<ResponseEntity<JsonNode>> together(Callable<ResponseEntity<JsonNode>> first,
      Callable<ResponseEntity<JsonNode>> second) throws Exception {
    var executor = Executors.newFixedThreadPool(2);
    CountDownLatch gate = new CountDownLatch(1);
    try {
      var one = executor.submit(() -> { gate.await(5, TimeUnit.SECONDS); return first.call(); });
      var two = executor.submit(() -> { gate.await(5, TimeUnit.SECONDS); return second.call(); });
      gate.countDown();
      return List.of(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS));
    } finally {
      executor.shutdownNow();
      executor.awaitTermination(5, TimeUnit.SECONDS);
    }
  }
}
