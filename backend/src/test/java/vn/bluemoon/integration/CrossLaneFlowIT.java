package vn.bluemoon.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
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

/**
 * One continuous story across lanes B, C, D and E on real PostgreSQL, driven only through the HTTP API
 * (the first ownership period is imported by SQL because initial-owner entry is deferred, ADR/B plan):
 * people -> apartment -> household with a member -> occupancy -> temporary absence and residence ->
 * head transfer -> owner transfer -> fee rates and billing for the new owner -> closing the household.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class CrossLaneFlowIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);
  private final List<UUID> people = new ArrayList<>();
  private UUID apartment;
  private UUID household;

  @AfterEach
  void cleanUp() {
    jdbc.update("DELETE FROM mandatory_charge WHERE apartment_id = ?", apartment);
    jdbc.update("DELETE FROM billing_cycle WHERE billing_month = ?", LocalDate.of(year, 6, 1));
    jdbc.update("DELETE FROM fee_rate WHERE valid_months && daterange(?, ?, '[)')",
        LocalDate.of(year, 6, 1), LocalDate.of(year, 7, 1));
    if (household != null) {
      jdbc.update("DELETE FROM temporary_residence WHERE household_id = ?", household);
      jdbc.update("DELETE FROM temporary_absence WHERE household_id = ?", household);
      jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", household);
      jdbc.update("DELETE FROM household_membership WHERE household_id = ?", household);
      jdbc.update("DELETE FROM household_occupancy WHERE household_id = ?", household);
      jdbc.update("DELETE FROM household WHERE id = ?", household);
    }
    if (apartment != null) {
      jdbc.update("DELETE FROM apartment_ownership WHERE apartment_id = ?", apartment);
      jdbc.update("DELETE FROM apartment WHERE id = ?", apartment);
    }
    for (UUID id : people) jdbc.update("DELETE FROM person WHERE id = ?", id);
  }

  @Test
  void runsTheWholeResidenceAndBillingLifecycle() {
    // Lane C: the people involved.
    UUID owner = createPerson("Chủ hộ Một");
    UUID member = createPerson("Thành viên Hai");
    UUID guest = createPerson("Khách Ba");
    UUID newOwner = createPerson("Chủ mới Bốn");

    // Lane B: an apartment whose first ownership period is imported.
    String code = "XL" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
    ResponseEntity<JsonNode> created = http.postForEntity("/api/v1/apartments",
        Map.of("code", code, "floor", 7, "areaSquareMeters", 80), JsonNode.class);
    assertThat(created.getStatusCode().value()).as(created.toString()).isEqualTo(201);
    apartment = UUID.fromString(created.getBody().get("id").asText());
    LocalDate since = today.minusDays(60);
    jdbc.update("INSERT INTO apartment_ownership(apartment_id, owner_person_id, valid_period) "
        + "VALUES (?, ?, daterange(?, NULL, '[)'))", apartment, owner, since);

    // Lane C: a household with a head and a member, living in the apartment as its owner.
    ResponseEntity<JsonNode> hh = http.postForEntity("/api/v1/households", Map.of("headPersonId", owner,
        "startDate", since.toString(), "memberPersonIds", List.of(member)), JsonNode.class);
    assertThat(hh.getStatusCode().value()).as(hh.toString()).isEqualTo(201);
    household = UUID.fromString(hh.getBody().get("id").asText());
    ResponseEntity<JsonNode> occupancy = http.postForEntity("/api/v1/apartments/" + apartment + "/occupancy",
        Map.of("householdId", household, "occupancyType", "OWNER_OCCUPIED", "startDate", since.toString()),
        JsonNode.class);
    assertThat(occupancy.getStatusCode().value()).as(occupancy.toString()).isEqualTo(201);
    assertThat(get("/api/v1/apartments/" + apartment).get("currentHousehold").get("id").asText())
        .isEqualTo(household.toString());

    // Lane D: a member is temporarily away and a guest is temporarily resident.
    ResponseEntity<JsonNode> absence = http.postForEntity("/api/v1/temporary-absences", Map.of(
        "personId", member, "householdId", household, "startDate", today.minusDays(2).toString(),
        "expectedEndDate", today.plusDays(20).toString(), "destination", "Đà Nẵng", "reason", "Công tác"),
        JsonNode.class);
    assertThat(absence.getStatusCode().value()).as(absence.toString()).isEqualTo(201);
    ResponseEntity<JsonNode> residence = http.postForEntity("/api/v1/temporary-residences", Map.of(
        "personId", guest, "householdId", household, "apartmentId", apartment,
        "startDate", today.minusDays(1).toString(), "expectedEndDate", today.plusDays(30).toString(),
        "previousLocation", "Huế", "reason", "Thăm thân"), JsonNode.class);
    assertThat(residence.getStatusCode().value()).as(residence.toString()).isEqualTo(201);

    // Lane C: head transfer keeps both terms in the history.
    ResponseEntity<JsonNode> transfer = http.postForEntity("/api/v1/households/" + household + "/head/transfer",
        Map.of("newHeadPersonId", member, "effectiveDate", today.minusDays(5).toString()), JsonNode.class);
    assertThat(transfer.getStatusCode().value()).as(transfer.toString()).isEqualTo(201);
    assertThat(get("/api/v1/households/" + household + "/head-history")).hasSize(2);

    // Lane B: ownership changes hands but the household keeps living there.
    ResponseEntity<JsonNode> ownerTransfer = http.postForEntity("/api/v1/apartments/" + apartment + "/owner-transfer",
        Map.of("newOwnerId", newOwner, "effectiveDate", today.minusDays(10).toString()), JsonNode.class);
    assertThat(ownerTransfer.getStatusCode().value()).as(ownerTransfer.toString()).isEqualTo(201);
    assertThat(get("/api/v1/apartments/" + apartment + "/ownership-history")).hasSize(2);
    assertThat(get("/api/v1/apartments/" + apartment).get("currentHousehold").get("id").asText())
        .isEqualTo(household.toString());

    // Lane E: a billing month after the transfer charges the new owner for this apartment.
    LocalDate month = LocalDate.of(year, 6, 1);
    jdbc.update("INSERT INTO fee_rate(fee_code, rate_vnd_per_square_meter, valid_months) VALUES "
        + "('SERVICE_FEE', 2505, daterange(?, ?, '[)')), ('MANAGEMENT_FEE', 7000, daterange(?, ?, '[)'))",
        month, month.plusMonths(1), month, month.plusMonths(1));
    ResponseEntity<JsonNode> cycle = http.postForEntity("/api/v1/billing-cycles",
        Map.of("month", month.toString(), "dueDate", month.plusDays(14).toString()), JsonNode.class);
    assertThat(cycle.getStatusCode().value()).as(cycle.toString()).isEqualTo(201);
    List<Map<String, Object>> charges = jdbc.queryForList(
        "SELECT owner_person_id, amount_due FROM mandatory_charge WHERE apartment_id = ? ORDER BY fee_code",
        apartment);
    assertThat(charges).hasSize(2);
    assertThat(charges).allSatisfy(row -> assertThat(row.get("owner_person_id")).isEqualTo(newOwner));
    assertThat(charges.stream().mapToLong(row -> ((Number) row.get("amount_due")).longValue()).sum())
        .isEqualTo(80L * 2505 + 80L * 7000);

    // Lane C: the household cannot close while it has members, and closing needs no members and no occupancy.
    ResponseEntity<JsonNode> early = http.postForEntity("/api/v1/households/" + household + "/close",
        Map.of("closeReason", "Chuyển đi"), JsonNode.class);
    assertThat(early.getStatusCode().value()).isEqualTo(409);

    // Lane D: temporary records depend on the membership and occupancy, so they end first.
    for (String record : List.of("temporary-absences/" + absence.getBody().get("id").asText(),
        "temporary-residences/" + residence.getBody().get("id").asText())) {
      ResponseEntity<JsonNode> ended = http.postForEntity("/api/v1/" + record + "/end",
          Map.of("actualEndDate", today.toString()), JsonNode.class);
      assertThat(ended.getStatusCode().value()).as(ended.toString()).isEqualTo(200);
    }
    // The head may not leave while the household still occupies the apartment, so end the occupancy first.
    // The owner transfer split the occupancy at its effective date, so the current period is the one to end.
    String currentOccupancy = get("/api/v1/apartments/" + apartment).get("currentHousehold")
        .get("occupancyId").asText();
    ResponseEntity<JsonNode> moveOut = http.postForEntity("/api/v1/apartments/" + apartment + "/occupancy/"
        + currentOccupancy + "/end", Map.of("endDate", today.toString()), JsonNode.class);
    assertThat(moveOut.getStatusCode().value()).as(moveOut.toString()).isEqualTo(200);
    for (JsonNode membership : get("/api/v1/households/" + household).get("members")) {
      if (!membership.get("personId").asText().equals(member.toString())) {
        endMembership(membership);
      }
    }
    for (JsonNode membership : get("/api/v1/households/" + household).get("members")) {
      endMembership(membership);
    }
    ResponseEntity<JsonNode> closed = http.postForEntity("/api/v1/households/" + household + "/close",
        Map.of("closeReason", "Chuyển đi"), JsonNode.class);
    assertThat(closed.getStatusCode().value()).as(closed.toString()).isEqualTo(200);
    assertThat(closed.getBody().get("status").asText()).isEqualTo("CLOSED");
    assertThat(get("/api/v1/apartments/" + apartment).path("currentHousehold").isMissingNode()
        || get("/api/v1/apartments/" + apartment).path("currentHousehold").isNull()).isTrue();
  }

  private void endMembership(JsonNode membership) {
    if (membership.hasNonNull("endDate")) return;
    ResponseEntity<JsonNode> ended = http.postForEntity(
        "/api/v1/households/" + household + "/members/" + membership.get("id").asText() + "/end",
        Map.of("endDate", today.toString()), JsonNode.class);
    assertThat(ended.getStatusCode().value()).as(ended.toString()).isEqualTo(200);
  }

  private UUID createPerson(String name) {
    String token = UUID.randomUUID().toString().replace("-", "");
    String nationalId = String.format(Locale.ROOT, "%012d",
        Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 1_000_000_000_000L));
    ResponseEntity<JsonNode> response = http.postForEntity("/api/v1/people", Map.of("fullName", name,
        "email", "xl-" + token + "@example.invalid", "nationalId", nationalId), JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    UUID id = UUID.fromString(response.getBody().get("id").asText());
    people.add(id);
    return id;
  }

  private JsonNode get(String path) {
    ResponseEntity<JsonNode> response = http.getForEntity(path, JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(200);
    return response.getBody();
  }
}
