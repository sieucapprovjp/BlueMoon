package vn.bluemoon.temporaryrecord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.PATCH;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** Real HTTP and PostgreSQL 18. C3/B3 data is isolated fixture data, never a runtime seed. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class TemporaryRecordIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
  private final LocalDate start = today.plusDays(1);
  private UUID person;
  private UUID guest;
  private UUID household;
  private UUID apartment;

  @BeforeEach
  void setUp() {
    String token = UUID.randomUUID().toString().replace("-", "");
    String nationalId = String.format("%012d", Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 1_000_000_000_000L));
    person = jdbc.queryForObject("""
        INSERT INTO person(full_name, search_name, email, national_id)
        VALUES ('D2 Head', 'd2 head', ?, ?) RETURNING id
        """, UUID.class, "d2-" + token + "@example.invalid", nationalId);
    guest = jdbc.queryForObject("INSERT INTO person(full_name, search_name) VALUES ('D2 Guest', 'd2 guest') RETURNING id", UUID.class);
    household = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    apartment = jdbc.queryForObject("INSERT INTO apartment(code, floor, area_square_meters) VALUES (?, 1, 70) RETURNING id",
        UUID.class, "D2" + token.substring(0, 16).toUpperCase(java.util.Locale.ROOT));
    jdbc.update("INSERT INTO household_membership(household_id, person_id, valid_period) VALUES (?, ?, daterange(?, ?, '[)'))",
        household, person, today.minusDays(100), today.plusDays(100));
    jdbc.update("INSERT INTO household_head_term(household_id, person_id, valid_period) VALUES (?, ?, daterange(?, ?, '[)'))",
        household, person, today.minusDays(100), today.plusDays(100));
    jdbc.update("INSERT INTO apartment_ownership(apartment_id, owner_person_id, valid_period) VALUES (?, ?, daterange(?, NULL, '[)'))",
        apartment, person, today.minusDays(100));
    jdbc.update("""
        INSERT INTO household_occupancy(household_id, apartment_id, occupancy_type, valid_period)
        VALUES (?, ?, 'OWNER_OCCUPIED', daterange(?, ?, '[)'))
        """, household, apartment, today.minusDays(100), today.plusDays(100));
  }

  @AfterEach
  void cleanUp() {
    jdbc.update("DELETE FROM temporary_absence WHERE household_id = ?", household);
    jdbc.update("DELETE FROM temporary_residence WHERE household_id = ?", household);
    jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", household);
    jdbc.update("DELETE FROM household_membership WHERE household_id = ?", household);
    jdbc.update("DELETE FROM household_occupancy WHERE household_id = ?", household);
    jdbc.update("DELETE FROM apartment_ownership WHERE apartment_id = ?", apartment);
    jdbc.update("DELETE FROM household WHERE id = ?", household);
    jdbc.update("DELETE FROM apartment WHERE id = ?", apartment);
    jdbc.update("DELETE FROM person WHERE id IN (?, ?)", person, guest);
  }

  private String path(String kind) { return "/api/v1/temporary-" + kind; }

  private String table(String kind) { return kind.equals("absences") ? "temporary_absence" : "temporary_residence"; }

  private Map<String, Object> request(String kind, LocalDate from, LocalDate to) {
    Map<String, Object> body = new LinkedHashMap<>(Map.of("personId", kind.equals("absences") ? person : guest,
        "householdId", household, "startDate", from.toString(), "expectedEndDate", to.toString(), "reason", "Thăm gia đình"));
    body.put(kind.equals("absences") ? "destination" : "previousLocation", "Hà Nội");
    if (kind.equals("residences")) body.put("apartmentId", apartment);
    return body;
  }

  private JsonNode register(String kind, LocalDate from, LocalDate to) {
    var response = http.postForEntity(path(kind), request(kind, from, to), JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    return response.getBody();
  }

  private ResponseEntity<JsonNode> end(String kind, JsonNode record, LocalDate date) {
    return http.postForEntity(path(kind) + "/" + record.get("id").asText() + "/end",
        Map.of("actualEndDate", date.toString()), JsonNode.class);
  }

  private ResponseEntity<JsonNode> cancel(String kind, JsonNode record) {
    return http.postForEntity(path(kind) + "/" + record.get("id").asText() + "/cancel", null, JsonNode.class);
  }

  private void error(ResponseEntity<JsonNode> response, int status, String code) {
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(status);
    assertThat(response.getBody().at("/error/code").asText()).isEqualTo(code);
    assertThat(response.getBody().at("/error/requestId").asText()).isNotBlank();
  }

  private JsonNode list(String kind, String query) {
    var response = http.getForEntity(path(kind) + "?householdId=" + household + query, JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(200);
    return response.getBody();
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void registrationAndEarlyEndPreserveHistoryAndUseUuidV7(String kind) {
    JsonNode record = register(kind, start, start.plusDays(10));
    assertThat(UUID.fromString(record.get("id").asText()).version()).isEqualTo(7);
    assertThat(record.get("status").asText()).isEqualTo("REGISTERED");
    assertThat(record.has("actualEndDate")).isFalse();
    assertThat(record.has("cancelledAt")).isFalse();
    assertThat(record.get("createdAt").asText()).endsWith("Z");
    assertThat(record.get("reason").asText()).isEqualTo("Thăm gia đình");
    var ended = end(kind, record, start.plusDays(5));
    assertThat(ended.getStatusCode().value()).isEqualTo(200);
    assertThat(ended.getBody().get("status").asText()).isEqualTo("ENDED");
    assertThat(ended.getBody().get("actualEndDate").asText()).isEqualTo(start.plusDays(5).toString());
    assertThat(ended.getBody().get("expectedEndDate")).isEqualTo(record.get("expectedEndDate"));
    assertThat(ended.getBody().get("createdAt")).isEqualTo(record.get("createdAt"));
    assertThat(ended.getBody().has("cancelledAt")).isFalse();
    error(end(kind, record, start.plusDays(6)), 409, "TEMPORARY_RECORD_STATE_CONFLICT");
    error(cancel(kind, record), 409, "TEMPORARY_RECORD_STATE_CONFLICT");
    // The actual end, not the expected end, now controls exclusion.
    register(kind, start.plusDays(5), start.plusDays(8));
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void cancellationReleasesOverlapButRetainsHistoricalRowAndCoverage(String kind) {
    JsonNode record = register(kind, start, start.plusDays(10));
    var cancelled = cancel(kind, record);
    assertThat(cancelled.getStatusCode().value()).isEqualTo(200);
    assertThat(cancelled.getBody().get("status").asText()).isEqualTo("CANCELLED");
    assertThat(cancelled.getBody().get("cancelledAt").asText()).endsWith("Z");
    assertThat(cancelled.getBody().has("actualEndDate")).isFalse();
    error(cancel(kind, record), 409, "TEMPORARY_RECORD_STATE_CONFLICT");
    error(end(kind, record, start.plusDays(5)), 409, "TEMPORARY_RECORD_STATE_CONFLICT");
    if (kind.equals("absences")) {
      jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", household);
      assertThatThrownBy(() -> jdbc.update("DELETE FROM household_membership WHERE household_id = ?", household))
          .isInstanceOf(DataIntegrityViolationException.class);
    } else {
      assertThatThrownBy(() -> jdbc.update("DELETE FROM household_occupancy WHERE household_id = ?", household))
          .isInstanceOf(DataIntegrityViolationException.class);
    }
    register(kind, start, start.plusDays(10));
    assertThat(list(kind, "").get("totalElements").asInt()).isEqualTo(2);
    assertThat(list(kind, "&status=CANCELLED").get("items").get(0).get("id")).isEqualTo(record.get("id"));
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void sameTypeOverlapIs409ButAdjacentPeriodsAreAllowed(String kind) {
    register(kind, start, start.plusDays(10));
    error(http.postForEntity(path(kind), request(kind, start.plusDays(5), start.plusDays(11)), JsonNode.class),
        409, "TEMPORARY_RECORD_OVERLAP");
    register(kind, start.plusDays(10), start.plusDays(12));
    assertThat(list(kind, "").get("totalElements").asInt()).isEqualTo(2);
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void fullTemporalCoverageIsRequiredAndFailedRegistrationRollsBack(String kind) {
    error(http.postForEntity(path(kind), request(kind, start, today.plusDays(101)), JsonNode.class),
        422, "VALIDATION_FAILED");
    assertThat(list(kind, "").get("totalElements").asInt()).isZero();
    register(kind, start, start.plusDays(2));
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void coverageMaySpanAdjacentParentPeriodsButNeverAGap(String kind) {
    boolean absence = kind.equals("absences");
    String parent = absence ? "household_membership" : "household_occupancy";
    LocalDate split = start.plusDays(5);
    if (absence) jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", household);
    jdbc.update("UPDATE " + parent + " SET valid_period = daterange(lower(valid_period), ?, '[)') WHERE household_id = ?",
        split, household);
    UUID next;
    if (absence) {
      next = jdbc.queryForObject("INSERT INTO household_membership(household_id, person_id, valid_period) VALUES (?, ?, daterange(?, ?, '[)')) RETURNING id",
          UUID.class, household, person, split.plusDays(1), today.plusDays(100));
    } else {
      next = jdbc.queryForObject("INSERT INTO household_occupancy(household_id, apartment_id, occupancy_type, valid_period) VALUES (?, ?, 'OWNER_OCCUPIED', daterange(?, ?, '[)')) RETURNING id",
          UUID.class, household, apartment, split.plusDays(1), today.plusDays(100));
    }
    error(http.postForEntity(path(kind), request(kind, start, start.plusDays(10)), JsonNode.class),
        422, "VALIDATION_FAILED");
    jdbc.update("UPDATE " + parent + " SET valid_period = daterange(?, upper(valid_period), '[)') WHERE id = ?", split, next);
    if (absence) {
      jdbc.update("INSERT INTO household_head_term(household_id, person_id, valid_period) VALUES (?, ?, daterange(?, ?, '[)'))",
          household, person, today.minusDays(100), today.plusDays(100));
    }
    register(kind, start, start.plusDays(10));
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void endRechecksCoverageAndOverlapWithoutPartiallyChangingTheRecord(String kind) {
    JsonNode record = register(kind, start, start.plusDays(2));
    error(end(kind, record, start), 422, "VALIDATION_FAILED");
    error(end(kind, record, start.minusDays(1)), 422, "VALIDATION_FAILED");
    error(end(kind, record, today.plusDays(101)), 422, "VALIDATION_FAILED");
    register(kind, start.plusDays(5), start.plusDays(10));
    error(end(kind, record, start.plusDays(6)), 409, "TEMPORARY_RECORD_OVERLAP");
    assertThat(jdbc.queryForObject("SELECT status FROM " + table(kind) + " WHERE id = ?", String.class,
        UUID.fromString(record.get("id").asText()))).isEqualTo("REGISTERED");
    assertThat(end(kind, record, start.plusDays(4)).getStatusCode().value()).isEqualTo(200);
  }

  private ResponseEntity<JsonNode> edit(String kind, JsonNode record, Map<String, Object> changes) {
    return http.exchange(path(kind) + "/" + record.get("id").asText(), PATCH, new HttpEntity<>(changes), JsonNode.class);
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void editChangesOnlySuppliedFieldsAndKeepsIdentityAndStatus(String kind) {
    JsonNode record = register(kind, start, start.plusDays(10));
    String place = kind.equals("absences") ? "destination" : "previousLocation";
    var response = edit(kind, record, Map.of("expectedEndDate", start.plusDays(12).toString(), place, "Huế"));
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(200);
    JsonNode edited = response.getBody();
    assertThat(edited.get("expectedEndDate").asText()).isEqualTo(start.plusDays(12).toString());
    assertThat(edited.get(place).asText()).isEqualTo("Huế");
    assertThat(edited.get("reason").asText()).isEqualTo("Thăm gia đình");
    assertThat(edited.get("startDate").asText()).isEqualTo(start.toString());
    for (String field : new String[] {"id", "personId", "householdId", "status", "createdAt"}) {
      assertThat(edited.get(field)).isEqualTo(record.get(field));
    }
    assertThat(edited.get("updatedAt").asText()).isNotEqualTo(record.get("updatedAt").asText());
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void editRevalidatesOrderingOverlapAndCoverageWithoutPartialChange(String kind) {
    JsonNode record = register(kind, start, start.plusDays(5));
    error(edit(kind, record, Map.of()), 422, "VALIDATION_FAILED");
    error(edit(kind, record, Map.of("startDate", start.plusDays(5).toString())), 422, "VALIDATION_FAILED");
    // Membership/occupancy ends at today+100, so a longer period leaves a gap (checked before any neighbour exists).
    error(edit(kind, record, Map.of("expectedEndDate", today.plusDays(101).toString(), "reason", "Changed")),
        422, "VALIDATION_FAILED");
    register(kind, start.plusDays(10), start.plusDays(15));
    error(edit(kind, record, Map.of("expectedEndDate", start.plusDays(11).toString())), 409, "TEMPORARY_RECORD_OVERLAP");
    var stored = jdbc.queryForMap("SELECT expected_end_date, reason FROM " + table(kind) + " WHERE id = ?",
        UUID.fromString(record.get("id").asText()));
    assertThat(stored.get("expected_end_date").toString()).isEqualTo(start.plusDays(5).toString());
    assertThat(stored.get("reason")).isEqualTo("Thăm gia đình");
    // Adjacent is allowed: the new end may touch the next period's start.
    assertThat(edit(kind, record, Map.of("expectedEndDate", start.plusDays(10).toString())).getStatusCode().value())
        .isEqualTo(200);
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void onlyRegisteredRecordsCanBeEditedAndUnknownIdsReturn404(String kind) {
    JsonNode ended = register(kind, start, start.plusDays(5));
    assertThat(end(kind, ended, start.plusDays(2)).getStatusCode().value()).isEqualTo(200);
    error(edit(kind, ended, Map.of("reason", "Late")), 409, "TEMPORARY_RECORD_STATE_CONFLICT");
    JsonNode cancelled = register(kind, start.plusDays(20), start.plusDays(25));
    assertThat(cancel(kind, cancelled).getStatusCode().value()).isEqualTo(200);
    error(edit(kind, cancelled, Map.of("reason", "Late")), 409, "TEMPORARY_RECORD_STATE_CONFLICT");
    var missing = http.exchange(path(kind) + "/" + UUID.randomUUID(), PATCH, new HttpEntity<>(Map.of("reason", "x")),
        JsonNode.class);
    error(missing, 404, "RESOURCE_NOT_FOUND");
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void halfOpenFiltersUseActualEndAndCombineWithStatusAndPerson(String kind) {
    JsonNode record = register(kind, start, start.plusDays(10));
    assertThat(list(kind, "&dateFrom=" + start.plusDays(10)).get("totalElements").asInt()).isZero();
    assertThat(list(kind, "&dateTo=" + start).get("totalElements").asInt()).isZero();
    assertThat(list(kind, "&dateFrom=" + start.plusDays(9) + "&dateTo=" + start.plusDays(11))
        .get("totalElements").asInt()).isEqualTo(1);
    assertThat(end(kind, record, start.plusDays(5)).getStatusCode().value()).isEqualTo(200);
    assertThat(list(kind, "&dateFrom=" + start.plusDays(5)).get("totalElements").asInt()).isZero();
    assertThat(list(kind, "&dateTo=" + start.plusDays(1) + "&status=ENDED&personId="
        + (kind.equals("absences") ? person : guest)).get("totalElements").asInt()).isEqualTo(1);
    assertThat(list(kind, "&status=REGISTERED").get("totalElements").asInt()).isZero();
    assertThat(list(kind, "&personId=" + UUID.randomUUID()).get("totalElements").asInt()).isZero();
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void paginationIsFlatStableAndDoesNotLoseTotalsBeyondLastPage(String kind) {
    JsonNode first = register(kind, start, start.plusDays(2));
    cancel(kind, first);
    JsonNode second = register(kind, start, start.plusDays(3));
    List<String> ordered = new ArrayList<>(List.of(first.get("id").asText(), second.get("id").asText()));
    ordered.sort(String::compareTo);
    JsonNode page = list(kind, "&page=0&size=1");
    assertThat(page.get("page").asInt()).isZero();
    assertThat(page.get("size").asInt()).isEqualTo(1);
    assertThat(page.get("totalElements").asInt()).isEqualTo(2);
    assertThat(page.get("totalPages").asInt()).isEqualTo(2);
    assertThat(page.get("items").get(0).get("id").asText()).isEqualTo(ordered.get(0));
    assertThat(list(kind, "&page=1&size=1").get("items").get(0).get("id").asText()).isEqualTo(ordered.get(1));
    JsonNode beyond = list(kind, "&page=2147483647&size=100");
    assertThat(beyond.get("items")).isEmpty();
    assertThat(beyond.get("totalElements").asInt()).isEqualTo(2);
    assertThat(beyond.get("totalPages").asInt()).isEqualTo(1);
    for (String field : List.of("startDate", "expectedEndDate", "createdAt")) {
      assertThat(list(kind, "&sort=" + field + ",asc").get("items").size()).isEqualTo(2);
      assertThat(list(kind, "&sort=" + field + ",desc").get("items").size()).isEqualTo(2);
    }
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void missingReferencesAndRecordsReturn404(String kind) {
    var original = request(kind, start, start.plusDays(2));
    for (String field : kind.equals("absences") ? List.of("personId", "householdId")
        : List.of("personId", "householdId", "apartmentId")) {
      var body = new LinkedHashMap<>(original); body.put(field, UUID.randomUUID());
      error(http.postForEntity(path(kind), body, JsonNode.class), 404, "RESOURCE_NOT_FOUND");
    }
    error(http.postForEntity(path(kind) + "/" + UUID.randomUUID() + "/cancel", null, JsonNode.class),
        404, "RESOURCE_NOT_FOUND");
    error(http.postForEntity(path(kind) + "/" + UUID.randomUUID() + "/end",
        Map.of("actualEndDate", start.plusDays(1).toString()), JsonNode.class), 404, "RESOURCE_NOT_FOUND");
    assertThat(list(kind, "").get("totalPages").asInt()).isZero();
  }

  @Test
  void absenceRequiresCurrentMembershipAndResidenceNeverCreatesMembership() {
    var absence = request("absences", start, start.plusDays(2)); absence.put("personId", guest);
    error(http.postForEntity(path("absences"), absence, JsonNode.class), 422, "VALIDATION_FAILED");
    long before = jdbc.queryForObject("SELECT count(*) FROM household_membership WHERE household_id = ?", Long.class, household);
    JsonNode residence = register("residences", start, start.plusDays(2));
    assertThat(jdbc.queryForObject("SELECT count(*) FROM household_membership WHERE household_id = ?", Long.class, household))
        .isEqualTo(before);
    assertThat(residence.get("apartmentId").asText()).isEqualTo(apartment.toString());
    assertThat(residence.has("destination")).isFalse();
    assertThat(register("absences", start, start.plusDays(2)).has("apartmentId")).isFalse();
  }

  @Test
  void futureMembershipCoverageDoesNotReplaceCurrentMembership() {
    jdbc.update("INSERT INTO household_membership(household_id, person_id, valid_period) VALUES (?, ?, daterange(?, ?, '[)'))",
        household, guest, start, start.plusDays(10));
    var absence = request("absences", start, start.plusDays(2)); absence.put("personId", guest);
    error(http.postForEntity(path("absences"), absence, JsonNode.class), 422, "VALIDATION_FAILED");
  }

  @Test
  void separateRecordTypesDoNotIntroduceACrossTypeExclusion() {
    register("absences", start, start.plusDays(2));
    var residence = request("residences", start, start.plusDays(2)); residence.put("personId", person);
    assertThat(http.postForEntity(path("residences"), residence, JsonNode.class).getStatusCode().value()).isEqualTo(201);
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void expectedEndDoesNotAutomaticallyChangeStatus(String kind) {
    JsonNode record = register(kind, today.minusDays(10), today.minusDays(5));
    assertThat(record.get("status").asText()).isEqualTo("REGISTERED");
    assertThat(list(kind, "&status=REGISTERED").get("totalElements").asInt()).isEqualTo(1);
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void concurrentOverlappingRegistrationsHaveOneWinner(String kind) throws Exception {
    var executor = Executors.newFixedThreadPool(2);
    CountDownLatch gate = new CountDownLatch(1);
    try {
      var task = (java.util.concurrent.Callable<ResponseEntity<JsonNode>>) () -> {
        gate.await(5, TimeUnit.SECONDS);
        return http.postForEntity(path(kind), request(kind, start, start.plusDays(10)), JsonNode.class);
      };
      var one = executor.submit(task); var two = executor.submit(task); gate.countDown();
      var responses = List.of(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
      assertThat(responses.stream().map(r -> r.getStatusCode().value()).toList()).containsExactlyInAnyOrder(201, 409);
      responses.stream().filter(r -> r.getStatusCode().value() == 409)
          .forEach(r -> error(r, 409, "TEMPORARY_RECORD_OVERLAP"));
      assertThat(list(kind, "").get("totalElements").asInt()).isEqualTo(1);
    } finally {
      executor.shutdownNow(); executor.awaitTermination(5, TimeUnit.SECONDS);
    }
  }

  @ParameterizedTest @ValueSource(strings = {"absences", "residences"})
  void concurrentEndAndCancelHaveOneWinner(String kind) throws Exception {
    JsonNode record = register(kind, start, start.plusDays(10));
    var executor = Executors.newFixedThreadPool(2);
    CountDownLatch gate = new CountDownLatch(1);
    try {
      var one = executor.submit(() -> { gate.await(5, TimeUnit.SECONDS); return end(kind, record, start.plusDays(2)); });
      var two = executor.submit(() -> { gate.await(5, TimeUnit.SECONDS); return cancel(kind, record); });
      gate.countDown();
      var responses = List.of(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
      assertThat(responses.stream().map(r -> r.getStatusCode().value()).toList()).containsExactlyInAnyOrder(200, 409);
      responses.stream().filter(r -> r.getStatusCode().value() == 409)
          .forEach(r -> error(r, 409, "TEMPORARY_RECORD_STATE_CONFLICT"));
      String finalStatus = list(kind, "").get("items").get(0).get("status").asText();
      assertThat(finalStatus).isIn("ENDED", "CANCELLED");
    } finally {
      executor.shutdownNow(); executor.awaitTermination(5, TimeUnit.SECONDS);
    }
  }
}
