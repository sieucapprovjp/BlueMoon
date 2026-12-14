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
    ResponseEntity<JsonNode> created = fixture().register(" 59a1 " + tag + "x ", "MOTORCYCLE",
        home.householdId(), start);

    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    JsonNode vehicle = created.getBody();
    assertThat(vehicle.get("plateNumber").asText()).isEqualTo("59A1" + tag + "X");
    assertThat(vehicle.get("vehicleType").asText()).isEqualTo("MOTORCYCLE");
    assertThat(vehicle.get("registrations")).hasSize(1);
    JsonNode registration = vehicle.get("registrations").get(0);
    assertThat(registration.get("status").asText()).isEqualTo("ACTIVE");
    assertThat(registration.get("householdId").asText()).isEqualTo(home.householdId().toString());
    assertThat(registration.get("apartmentId").asText()).isEqualTo(home.apartmentId().toString());
    assertThat(registration.get("apartmentCode").asText()).isEqualTo(home.apartmentCode());
    assertThat(registration.get("startDate").asText()).isEqualTo(start.toString());
    assertThat(registration.get("effectiveTo").isNull()).isTrue();

    String id = vehicle.get("id").asText();
    assertThat(fixture().get("/api/v1/vehicles/" + id).getBody().get("registrations")).hasSize(1);
    assertThat(fixture().get("/api/v1/vehicles/" + UUID.randomUUID()).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);

    JsonNode byHousehold = fixture().get("/api/v1/vehicles?householdId=" + home.householdId()
        + "&vehicleType=MOTORCYCLE&activeOn=" + start).getBody();
    assertThat(byHousehold.get("items")).hasSize(1);
    assertThat(fixture().get("/api/v1/vehicles?householdId=" + home.householdId() + "&vehicleType=CAR")
        .getBody().get("items")).isEmpty();
    assertThat(fixture().get("/api/v1/vehicles?householdId=" + home.householdId() + "&activeOn="
        + start.minusDays(1)).getBody().get("items")).isEmpty();
    assertThat(fixture().get("/api/v1/vehicles?apartmentId=" + home.apartmentId()).getBody()
        .get("items")).hasSize(1);
    assertThat(fixture().get("/api/v1/vehicles?vehicleType=BICYCLE").getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void rejectsInvalidRegistrations() {
    LocalDate since = LocalDate.now().minusDays(90);
    LocalDate start = LocalDate.now().minusDays(5);
    Home home = fixture().home(since, true);

    assertThat(fixture().register("   ", "CAR", home.householdId(), start).getStatusCode())
        .isIn(HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_REQUEST);
    assertThat(fixture().register("A".repeat(33), "CAR", home.householdId(), start).getStatusCode())
        .isIn(HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_REQUEST);
    assertThat(fixture().register(plate("P"), "BICYCLE", home.householdId(), start).getStatusCode())
        .isIn(HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_REQUEST);
    assertThat(fixture().register(plate("U"), "CAR", UUID.randomUUID(), start).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
    // The household occupied nothing before its occupancy began.
    ResponseEntity<JsonNode> early = fixture().register(plate("E"), "CAR", home.householdId(), since.minusDays(1));
    assertThat(early.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(V2Fixture.code(early)).isEqualTo("OCCUPANCY_COVERAGE_REQUIRED");
    // A household that occupies nothing cannot register a vehicle.
    UUID loose = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    try {
      ResponseEntity<JsonNode> none = fixture().register(plate("N"), "CAR", loose, start);
      assertThat(none.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
      assertThat(V2Fixture.code(none)).isEqualTo("OCCUPANCY_COVERAGE_REQUIRED");
    } finally {
      jdbc.update("DELETE FROM household WHERE id = ?", loose);
    }
    assertThat(jdbc.queryForObject("SELECT count(*) FROM vehicle WHERE plate_number LIKE ?",
        Long.class, "%" + tag)).isZero();
  }

  @Test
  void blocksADoubleRegistrationOfOnePlate() {
    LocalDate start = LocalDate.now().minusDays(40);
    Home first = fixture().home(start, true);
    Home second = fixture().home(start, true);
    assertThat(fixture().register(plate("D"), "MOTORCYCLE", first.householdId(), start).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);

    ResponseEntity<JsonNode> twice = fixture().register(plate("d"), "MOTORCYCLE", second.householdId(), start);
    assertThat(twice.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(twice)).isEqualTo("VEHICLE_ALREADY_REGISTERED");
    // The same holds for another vehicle type, since a plate identifies one vehicle.
    ResponseEntity<JsonNode> other = fixture().register(plate("D"), "CAR", second.householdId(), start);
    assertThat(other.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(other)).isEqualTo("VEHICLE_ALREADY_REGISTERED");
  }

  @Test
  void deregistersThenAllowsAnotherHouseholdToRegisterTheSamePlate() {
    LocalDate start = LocalDate.now().minusDays(60);
    Home first = fixture().home(start, true);
    Home second = fixture().home(start, true);
    JsonNode vehicle = fixture().register(plate("R"), "MOTORCYCLE", first.householdId(), start).getBody();
    String id = vehicle.get("id").asText();
    String end = LocalDate.now().minusDays(10).toString();

    assertThat(fixture().post("/api/v1/vehicles/" + id + "/deregister", Map.of("effectiveTo", start.toString()))
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<JsonNode> ended = fixture().post("/api/v1/vehicles/" + id + "/deregister",
        Map.of("effectiveTo", end));
    assertThat(ended.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode registration = ended.getBody().get("registrations").get(0);
    assertThat(registration.get("status").asText()).isEqualTo("ENDED");
    assertThat(registration.get("effectiveTo").asText()).isEqualTo(end);

    ResponseEntity<JsonNode> again = fixture().post("/api/v1/vehicles/" + id + "/deregister",
        Map.of("effectiveTo", end));
    assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(again)).isEqualTo("VEHICLE_NOT_ACTIVE");
    assertThat(V2Fixture.code(fixture().patch("/api/v1/vehicles/" + id, Map.of("vehicleType", "CAR"))))
        .isEqualTo("VEHICLE_NOT_ACTIVE");

    // The ended period does not overlap a new one that starts on the end date.
    ResponseEntity<JsonNode> moved = fixture().register(plate("R"), "MOTORCYCLE", second.householdId(),
        LocalDate.now().minusDays(10));
    assertThat(moved.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(moved.getBody().get("id").asText()).isNotEqualTo(id);
    // Registering inside the ended period still conflicts.
    ResponseEntity<JsonNode> overlap = fixture().register(plate("R"), "MOTORCYCLE", first.householdId(),
        LocalDate.now().minusDays(20));
    assertThat(overlap.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(overlap)).isEqualTo("VEHICLE_ALREADY_REGISTERED");
    assertThat(fixture().post("/api/v1/vehicles/" + UUID.randomUUID() + "/deregister", Map.of("effectiveTo", end))
        .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void correctsAnOpenVehicle() {
    Home home = fixture().home(LocalDate.now().minusDays(90), true);
    Home other = fixture().home(LocalDate.now().minusDays(90), true);
    LocalDate registeredOn = LocalDate.now().minusDays(30);
    String id = fixture().register(plate("C"), "MOTORCYCLE", home.householdId(), registeredOn).getBody()
        .get("id").asText();

    assertThat(fixture().patch("/api/v1/vehicles/" + id, Map.of()).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<JsonNode> retyped = fixture().patch("/api/v1/vehicles/" + id, Map.of("vehicleType", "CAR"));
    assertThat(retyped.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(retyped.getBody().get("vehicleType").asText()).isEqualTo("CAR");
    ResponseEntity<JsonNode> replated = fixture().patch("/api/v1/vehicles/" + id,
        Map.of("plateNumber", plate("c") + " 2"));
    assertThat(replated.getBody().get("plateNumber").asText()).isEqualTo(plate("C") + "2");
    fixture().track(plate("C") + "2");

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
    assertThat(anonymous.postForEntity(base + "/api/v1/parking-charges/confirm",
        Map.of("billingMonth", "2100-01-01"), JsonNode.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(anonymous.getForEntity(base + "/api/v1/utility-notices", JsonNode.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }
}
