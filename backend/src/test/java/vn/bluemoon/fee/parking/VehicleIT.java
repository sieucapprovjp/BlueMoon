package vn.bluemoon.fee.parking;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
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
import vn.bluemoon.testsupport.V2Fixture;
import vn.bluemoon.testsupport.V2Fixture.Home;

/** FR-V2-001/005 on real HTTP and PostgreSQL 18: registration, deregistration, re-registration. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class VehicleIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private V2Fixture fixture;
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);
  private final String tag = Integer.toString(ThreadLocalRandom.current().nextInt(100000, 999999));

  private V2Fixture fixture() {
    if (fixture == null) fixture = new V2Fixture(jdbc, http);
    return fixture;
  }

  @AfterEach
  void cleanUp() {
    if (fixture != null) fixture.cleanUp();
  }

  private String plate(String prefix) {
    return prefix + tag;
  }

  @Test
  void registersNormalizesAndReadsBack() {
    LocalDate start = LocalDate.now().minusDays(5);
    Home home = fixture().home(start.minusDays(60), true);
    ResponseEntity<JsonNode> created = fixture().register(" 59a1-" + tag + ".x ", "MOTORCYCLE",
        home.householdId(), start);

    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    JsonNode vehicle = created.getBody();
    assertThat(vehicle.get("plateNumber").asText()).isEqualTo("59A1" + tag + "X");
    assertThat(vehicle.get("vehicleType").asText()).isEqualTo("MOTORCYCLE");
    assertThat(vehicle.get("status").asText()).isEqualTo("ACTIVE");
    assertThat(vehicle.get("registration").get("householdId").asText())
        .isEqualTo(home.householdId().toString());
    assertThat(vehicle.get("registration").get("apartmentCode").asText()).isEqualTo(home.apartmentCode());
    assertThat(vehicle.get("registration").get("startDate").asText()).isEqualTo(start.toString());
    assertThat(vehicle.get("registration").has("endDate")).isFalse();

    String id = vehicle.get("id").asText();
    JsonNode detail = fixture().get("/api/v1/vehicles/" + id).getBody();
    assertThat(detail.get("registrations")).hasSize(1);
    assertThat(fixture().get("/api/v1/vehicles/" + UUID.randomUUID()).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);

    JsonNode byPlate = fixture().get("/api/v1/vehicles?plate=59a1-" + tag + "x").getBody();
    assertThat(byPlate.get("totalElements").asLong()).isEqualTo(1);
    JsonNode byHousehold = fixture().get("/api/v1/vehicles?householdId=" + home.householdId()
        + "&vehicleType=MOTORCYCLE&status=ACTIVE").getBody();
    assertThat(byHousehold.get("items")).hasSize(1);
    assertThat(fixture().get("/api/v1/vehicles?householdId=" + home.householdId() + "&vehicleType=CAR")
        .getBody().get("items")).isEmpty();
    assertThat(fixture().get("/api/v1/vehicles?apartmentId=" + home.apartmentId()).getBody()
        .get("items")).hasSize(1);
  }

  @Test
  void rejectsInvalidRegistrations() {
    LocalDate since = LocalDate.now().minusDays(90);
    LocalDate start = LocalDate.now().minusDays(5);
    Home home = fixture().home(since, true);

    assertThat(fixture().register("--", "CAR", home.householdId(), start).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(fixture().register("AB", "CAR", home.householdId(), start).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(fixture().register(plate("P"), "BICYCLE", home.householdId(), start).getStatusCode())
        .isIn(HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_REQUEST);
    assertThat(fixture().register(plate("F"), "CAR", home.householdId(), LocalDate.now().plusDays(1))
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(fixture().register(plate("U"), "CAR", UUID.randomUUID(), start).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    // The household occupied nothing before its occupancy began.
    assertThat(fixture().register(plate("E"), "CAR", home.householdId(), since.minusDays(1))
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    // A household that occupies nothing cannot register a vehicle.
    UUID loose = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    try {
      assertThat(fixture().register(plate("N"), "CAR", loose, start).getStatusCode())
          .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    } finally {
      jdbc.update("DELETE FROM household WHERE id = ?", loose);
    }
    assertThat(jdbc.queryForObject("SELECT count(*) FROM vehicle WHERE plate_number LIKE ?",
        Long.class, "%" + tag)).isZero();
  }

  @Test
  void blocksADoubleRegistrationAndATypeConflict() {
    LocalDate start = LocalDate.now().minusDays(40);
    Home first = fixture().home(start, true);
    Home second = fixture().home(start, true);
    assertThat(fixture().register(plate("D"), "MOTORCYCLE", first.householdId(), start).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);

    ResponseEntity<JsonNode> twice = fixture().register(plate("D"), "MOTORCYCLE", second.householdId(), start);
    assertThat(twice.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(twice)).isEqualTo("VEHICLE_ALREADY_REGISTERED");

    ResponseEntity<JsonNode> mismatch = fixture().register(plate("D"), "CAR", second.householdId(), start);
    assertThat(mismatch.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(mismatch)).isEqualTo("VEHICLE_TYPE_MISMATCH");
  }

  @Test
  void deregistersThenAllowsAnotherHouseholdToRegisterTheSamePlate() {
    LocalDate start = LocalDate.now().minusDays(60);
    Home first = fixture().home(start, true);
    Home second = fixture().home(start, true);
    JsonNode vehicle = fixture().register(plate("R"), "MOTORCYCLE", first.householdId(), start).getBody();
    String id = vehicle.get("id").asText();
    String end = LocalDate.now().minusDays(10).toString();

    assertThat(fixture().post("/api/v1/vehicles/" + id + "/deregister", Map.of("endDate", start.toString()))
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<JsonNode> ended = fixture().post("/api/v1/vehicles/" + id + "/deregister", Map.of("endDate", end));
    assertThat(ended.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(ended.getBody().get("status").asText()).isEqualTo("ENDED");
    assertThat(ended.getBody().get("registration").get("endDate").asText()).isEqualTo(end);

    ResponseEntity<JsonNode> again = fixture().post("/api/v1/vehicles/" + id + "/deregister", Map.of("endDate", end));
    assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(again)).isEqualTo("VEHICLE_REGISTRATION_ENDED");

    // The ended period does not overlap a new one that starts on the end date.
    ResponseEntity<JsonNode> moved = fixture().register(plate("R"), "MOTORCYCLE", second.householdId(),
        LocalDate.now().minusDays(10));
    assertThat(moved.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    JsonNode detail = fixture().get("/api/v1/vehicles/" + id).getBody();
    assertThat(detail.get("registrations")).hasSize(2);
    assertThat(fixture().get("/api/v1/vehicles?status=ENDED&plate=" + plate("R")).getBody().get("items")).isEmpty();
    assertThat(fixture().post("/api/v1/vehicles/" + UUID.randomUUID() + "/deregister", Map.of("endDate", end))
        .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void correctsAVehicleUntilAParkingChargeLocksItsType() {
    LocalDate since = LocalDate.now().minusDays(90);
    LocalDate registeredOn = LocalDate.now().minusDays(30);
    Home home = fixture().home(since, true);
    JsonNode vehicle = fixture().register(plate("C"), "MOTORCYCLE", home.householdId(), registeredOn).getBody();
    String id = vehicle.get("id").asText();

    ResponseEntity<JsonNode> described = fixture().patch("/api/v1/vehicles/" + id, Map.of("description", "Red scooter"));
    assertThat(described.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(described.getBody().get("description").asText()).isEqualTo("Red scooter");
    assertThat(fixture().patch("/api/v1/vehicles/" + id, Map.of()).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(fixture().patch("/api/v1/vehicles/" + id, Map.of("vehicleType", "CAR")).getStatusCode())
        .isEqualTo(HttpStatus.OK);
    assertThat(fixture().patch("/api/v1/vehicles/" + id, Map.of("vehicleType", "MOTORCYCLE")).getStatusCode())
        .isEqualTo(HttpStatus.OK);

    // The open-ended registration covers a far-future month, so it is billed there.
    LocalDate month = LocalDate.of(year, 1, 1);
    fixture().cycle(month, month.plusDays(14));
    fixture().rate("MOTORCYCLE_PARKING", 70000, month, month.plusMonths(1));
    assertThat(fixture().post("/api/v1/parking-charges", Map.of("month", month.toString())).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    ResponseEntity<JsonNode> locked = fixture().patch("/api/v1/vehicles/" + id, Map.of("vehicleType", "CAR"));
    assertThat(locked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(locked)).isEqualTo("VEHICLE_TYPE_LOCKED");

    Home other = fixture().home(since, true);
    fixture().register(plate("T"), "CAR", other.householdId(), registeredOn);
    ResponseEntity<JsonNode> taken = fixture().patch("/api/v1/vehicles/" + id, Map.of("plateNumber", plate("T")));
    assertThat(taken.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(taken)).isEqualTo("VEHICLE_ALREADY_REGISTERED");
  }

  @Test
  void requiresStaffAuthentication() {
    TestRestTemplate anonymous = new TestRestTemplate();
    String base = http.getRootUri();
    assertThat(anonymous.getForEntity(base + "/api/v1/vehicles", JsonNode.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(anonymous.postForEntity(base + "/api/v1/parking-charges", Map.of("month", "2100-01-01"),
        JsonNode.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(anonymous.getForEntity(base + "/api/v1/utility-notices", JsonNode.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }
}
