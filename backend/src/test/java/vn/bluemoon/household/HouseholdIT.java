package vn.bluemoon.household;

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
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** C3 against real PostgreSQL 18: temporal membership/head constraints and the household lifecycle. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class HouseholdIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
  private final List<UUID> people = new ArrayList<>();
  private final List<UUID> households = new ArrayList<>();

  @AfterEach
  void cleanUp() {
    for (UUID h : households) {
      jdbc.update("DELETE FROM temporary_absence WHERE household_id = ?", h);
      jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", h);
      jdbc.update("DELETE FROM household_membership WHERE household_id = ?", h);
      jdbc.update("DELETE FROM household_occupancy WHERE household_id = ?", h);
      jdbc.update("DELETE FROM household WHERE id = ?", h);
    }
    for (UUID p : people) jdbc.update("DELETE FROM person WHERE id = ?", p);
  }

  private UUID person(boolean complete) {
    String token = UUID.randomUUID().toString().replace("-", "");
    String nationalId = String.format(Locale.ROOT, "%012d",
        Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 1_000_000_000_000L));
    UUID id = complete
        ? jdbc.queryForObject("INSERT INTO person(full_name, search_name, email, national_id) VALUES "
            + "('C3 Person', 'c3 person', ?, ?) RETURNING id", UUID.class, "c3-" + token + "@example.invalid", nationalId)
        : jdbc.queryForObject("INSERT INTO person(full_name, search_name) VALUES ('C3 Light', 'c3 light') "
            + "RETURNING id", UUID.class);
    people.add(id);
    return id;
  }

  private JsonNode create(UUID head, UUID... members) {
    var response = http.postForEntity("/api/v1/households", Map.of("headPersonId", head,
        "startDate", today.minusDays(10).toString(), "memberPersonIds", List.of(members)), JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    households.add(UUID.fromString(response.getBody().get("id").asText()));
    return response.getBody();
  }

  @Test
  void createsAHouseholdWithHeadAndMembersAndFindsItByFilters() {
    UUID head = person(true);
    UUID member = person(false);
    JsonNode household = create(head, member);
    assertThat(household.get("status").asText()).isEqualTo("ACTIVE");
    assertThat(household.get("activeMemberCount").asInt()).isEqualTo(2);
    assertThat(household.get("currentHead").get("personId").asText()).isEqualTo(head.toString());
    assertThat(household.get("members")).hasSize(2);

    var byHead = http.getForEntity("/api/v1/households?headPersonId=" + head, JsonNode.class);
    assertThat(byHead.getBody().get("totalElements").asLong()).isEqualTo(1);
    var byMember = http.getForEntity("/api/v1/households?memberPersonId=" + member, JsonNode.class);
    assertThat(byMember.getBody().get("items").get(0).get("id").asText()).isEqualTo(household.get("id").asText());
  }

  @Test
  void rejectsIncompleteHeadsOverlappingMembershipsAndUnknownPeople() {
    UUID light = person(false);
    var incomplete = http.postForEntity("/api/v1/households", Map.of("headPersonId", light,
        "startDate", today.toString()), JsonNode.class);
    assertThat(incomplete.getStatusCode().value()).isEqualTo(422);

    UUID head = person(true);
    create(head);
    UUID other = person(true);
    var overlap = http.postForEntity("/api/v1/households", Map.of("headPersonId", other,
        "startDate", today.minusDays(5).toString(), "memberPersonIds", List.of(head)), JsonNode.class);
    assertThat(overlap.getStatusCode().value()).isEqualTo(409);
    assertThat(overlap.getBody().get("error").get("code").asText()).isEqualTo("HOUSEHOLD_MEMBERSHIP_OVERLAP");

    var missing = http.postForEntity("/api/v1/households", Map.of("headPersonId", UUID.randomUUID(),
        "startDate", today.toString()), JsonNode.class);
    assertThat(missing.getStatusCode().value()).isEqualTo(404);
  }

  @Test
  void transfersHeadshipAndKeepsHistory() {
    UUID head = person(true);
    UUID next = person(true);
    JsonNode household = create(head, next);
    String id = household.get("id").asText();
    var transfer = http.postForEntity("/api/v1/households/" + id + "/head/transfer",
        Map.of("newHeadPersonId", next, "effectiveDate", today.minusDays(1).toString()), JsonNode.class);
    assertThat(transfer.getStatusCode().value()).as(transfer.toString()).isEqualTo(201);
    var history = http.getForEntity("/api/v1/households/" + id + "/head-history", JsonNode.class);
    assertThat(history.getBody()).hasSize(2);
    assertThat(history.getBody().get(0).get("personId").asText()).isEqualTo(next.toString());
    var again = http.postForEntity("/api/v1/households/" + id + "/head/transfer",
        Map.of("newHeadPersonId", next, "effectiveDate", today.toString()), JsonNode.class);
    assertThat(again.getStatusCode().value()).isEqualTo(409);
  }

  @Test
  void endingMembersAndClosingFollowTheHeadRules() {
    UUID head = person(true);
    UUID member = person(false);
    JsonNode household = create(head, member);
    String id = household.get("id").asText();
    String headMembership = null;
    String memberMembership = null;
    for (JsonNode m : household.get("members")) {
      if (m.get("personId").asText().equals(head.toString())) headMembership = m.get("id").asText();
      else memberMembership = m.get("id").asText();
    }
    var blocked = http.postForEntity("/api/v1/households/" + id + "/members/" + headMembership + "/end",
        Map.of("endDate", today.toString()), JsonNode.class);
    assertThat(blocked.getStatusCode().value()).isEqualTo(409);
    assertThat(blocked.getBody().get("error").get("code").asText()).isEqualTo("HOUSEHOLD_HEAD_TRANSFER_REQUIRED");

    var closeEarly = http.postForEntity("/api/v1/households/" + id + "/close", Map.of("closeReason", "moved"),
        JsonNode.class);
    assertThat(closeEarly.getStatusCode().value()).isEqualTo(409);

    assertThat(http.postForEntity("/api/v1/households/" + id + "/members/" + memberMembership + "/end",
        Map.of("endDate", today.toString()), JsonNode.class).getStatusCode().value()).isEqualTo(200);
    assertThat(http.postForEntity("/api/v1/households/" + id + "/members/" + headMembership + "/end",
        Map.of("endDate", today.toString()), JsonNode.class).getStatusCode().value()).isEqualTo(200);
    var closed = http.postForEntity("/api/v1/households/" + id + "/close", Map.of("closeReason", "moved"),
        JsonNode.class);
    assertThat(closed.getStatusCode().value()).as(closed.toString()).isEqualTo(200);
    assertThat(closed.getBody().get("status").asText()).isEqualTo("CLOSED");
    var addToClosed = http.postForEntity("/api/v1/households/" + id + "/members",
        Map.of("personId", member, "startDate", today.toString()), JsonNode.class);
    assertThat(addToClosed.getStatusCode().value()).isEqualTo(409);
  }

  @Test
  void endingAMembershipThatATemporaryAbsenceDependsOnIsRejected() {
    UUID head = person(true);
    UUID member = person(false);
    JsonNode household = create(head, member);
    String id = household.get("id").asText();
    jdbc.update("""
        INSERT INTO temporary_absence(person_id, household_id, start_date, expected_end_date, destination, reason, status)
        VALUES (?, ?, ?, ?, 'Hà Nội', 'Công tác', 'REGISTERED')
        """, member, UUID.fromString(id), today, today.plusDays(30));
    String membership = null;
    for (JsonNode m : household.get("members")) {
      if (m.get("personId").asText().equals(member.toString())) membership = m.get("id").asText();
    }
    var response = http.postForEntity("/api/v1/households/" + id + "/members/" + membership + "/end",
        Map.of("endDate", today.plusDays(1).toString()), JsonNode.class);
    assertThat(response.getStatusCode().value()).isEqualTo(409);
    assertThat(response.getBody().get("error").get("code").asText()).isEqualTo("TEMPORARY_RECORD_COVERAGE_CONFLICT");
  }

  @Test
  void transfersAMemberBetweenHouseholdsAtomically() {
    UUID head = person(true);
    UUID mover = person(false);
    UUID otherHead = person(true);
    JsonNode first = create(head, mover);
    JsonNode second = create(otherHead);
    var denied = http.postForEntity("/api/v1/households/" + second.get("id").asText() + "/members",
        Map.of("personId", mover, "startDate", today.toString()), JsonNode.class);
    assertThat(denied.getStatusCode().value()).isEqualTo(409);
    var moved = http.postForEntity("/api/v1/households/" + second.get("id").asText() + "/members",
        Map.of("personId", mover, "startDate", today.toString(), "endPriorMembership", true), JsonNode.class);
    assertThat(moved.getStatusCode().value()).as(moved.toString()).isEqualTo(201);
    var firstDetail = http.exchange("/api/v1/households/" + first.get("id").asText(), HttpMethod.GET, null,
        JsonNode.class);
    assertThat(firstDetail.getBody().get("activeMemberCount").asInt()).isEqualTo(1);
  }
}
