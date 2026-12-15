package vn.bluemoon.fee.parking;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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

/**
 * FR-V2-002/003/007 on real HTTP and PostgreSQL 18: rates, monthly confirmation, no proration,
 * multiple months, voiding, replacement, payment, and concurrency. Rate amounts are test data only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class ParkingBillingIT {
  private static final long MOTORCYCLE = 70_000;
  private static final long CAR = 1_200_000;

  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private V2Fixture fixture;
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);
  private final String tag = Integer.toString(ThreadLocalRandom.current().nextInt(100000, 999999));
  private final LocalDate since = LocalDate.now().minusDays(90);
  private final LocalDate registered = LocalDate.now().minusDays(20);

  private V2Fixture f() {
    if (fixture == null) fixture = new V2Fixture(jdbc, http);
    return fixture;
  }

  @AfterEach
  void cleanUp() {
    if (fixture != null) fixture.cleanUp();
  }

  private LocalDate month(int month) {
    return LocalDate.of(year, month, 1);
  }

  private String plate(String prefix) {
    return prefix + tag;
  }

  private void rates(LocalDate month) {
    f().rate("MOTORCYCLE_PARKING", MOTORCYCLE, month, month.plusMonths(1));
    f().rate("CAR_PARKING", CAR, month, month.plusMonths(1));
  }

  private ResponseEntity<JsonNode> confirm(LocalDate month) {
    return f().post("/api/v1/parking-charges/confirm", Map.of("billingMonth", month.toString()));
  }

  private ResponseEntity<JsonNode> preview(LocalDate month) {
    return f().post("/api/v1/parking-charges/preview", Map.of("billingMonth", month.toString()));
  }

  private JsonNode charges(LocalDate month) {
    return f().get("/api/v1/parking-charges?billingMonth=" + month + "&size=100").getBody();
  }

  private JsonNode charge(LocalDate month, String id) {
    for (JsonNode item : charges(month).get("items")) {
      if (item.get("id").asText().equals(id)) return item;
    }
    throw new AssertionError("No charge " + id);
  }

  private String chargeId(LocalDate month, String plateNumber) {
    for (JsonNode item : charges(month).get("items")) {
      if (item.get("plateNumber").asText().equals(plateNumber)) return item.get("id").asText();
    }
    throw new AssertionError("No charge for " + plateNumber);
  }

  @Test
  void previewsAndConfirmsOneFullMonthPerVehicleWithoutProration() {
    LocalDate month = month(3);
    Home first = f().home(since, true);
    Home second = f().home(since, true);
    assertThat(f().register(plate("M"), "MOTORCYCLE", first.householdId(), registered).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    assertThat(f().register(plate("N"), "MOTORCYCLE", first.householdId(), registered).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    assertThat(f().register(plate("C"), "CAR", second.householdId(), registered.plusDays(3)).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    rates(month);
    f().cycle(month, month.plusDays(14));

    ResponseEntity<JsonNode> previewed = preview(month);
    assertThat(previewed.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode preview = previewed.getBody();
    assertThat(preview.get("billingMonth").asText()).isEqualTo(month.toString());
    assertThat(preview.get("items")).hasSize(3);
    assertThat(preview.get("vehicleCount").asLong()).isEqualTo(3);
    assertThat(preview.get("totalAmountDue").asLong()).isEqualTo(2 * MOTORCYCLE + CAR);
    for (JsonNode item : preview.get("items")) {
      assertThat(item.get("amountDue").asLong()).isEqualTo(item.get("rateVndPerVehicle").asLong());
    }
    // A preview stores nothing.
    assertThat(charges(month).get("items")).isEmpty();

    ResponseEntity<JsonNode> created = confirm(month);
    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(created.getBody().get("chargeCount").asLong()).isEqualTo(3);
    assertThat(created.getBody().get("totalAmountDue").asLong()).isEqualTo(2 * MOTORCYCLE + CAR);
    assertThat(created.getBody().get("billingMonth").asText()).isEqualTo(month.toString());
    assertThat(created.getBody().get("items")).hasSize(3);
    assertThat(created.getBody().get("items").get(0).get("dueDate").asText()).isEqualTo(month.plusDays(14).toString());

    // Confirming again returns the existing batch and never double-charges.
    ResponseEntity<JsonNode> repeat = confirm(month);
    assertThat(repeat.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(repeat.getBody().get("chargeCount").asLong()).isEqualTo(3);
    assertThat(repeat.getBody().get("totalAmountDue").asLong()).isEqualTo(2 * MOTORCYCLE + CAR);
    assertThat(charges(month).get("items")).hasSize(3);
    assertThat(jdbc.queryForObject("SELECT parking_confirmed_at IS NOT NULL AND parking_confirmed_by IS NOT NULL"
        + " FROM billing_cycle WHERE billing_month = ?", Boolean.class, month)).isTrue();

    JsonNode charge = charges(month).get("items").get(0);
    assertThat(charge.get("paymentStatus").asText()).isEqualTo("UNPAID");
    assertThat(charge.get("outstandingAmount").asLong()).isEqualTo(charge.get("amountDue").asLong());
    assertThat(charge.get("ownerPersonId").asText()).isNotBlank();
    assertThat(charge.get("vehicleId").asText()).isNotBlank();
    assertThat(charge.get("feeRateId").asText()).isNotBlank();
    assertThat(f().get("/api/v1/parking-charges?billingMonth=" + month + "&status=VOID").getBody().get("items"))
        .isEmpty();
    assertThat(f().get("/api/v1/parking-charges?billingMonth=" + month + "&householdId=" + second.householdId())
        .getBody().get("items")).hasSize(1);
    assertThat(f().get("/api/v1/parking-charges?billingMonth=" + month + "&apartmentId="
        + first.apartmentId()).getBody().get("items")).hasSize(2);
  }

  @Test
  void blocksConfirmationWithoutACycleOrARateButNeedsOnlyRatesInUse() {
    LocalDate month = month(4);
    Home home = f().home(since, true);
    f().register(plate("M"), "MOTORCYCLE", home.householdId(), registered);

    ResponseEntity<JsonNode> noCycle = confirm(month);
    assertThat(noCycle.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(noCycle)).isEqualTo("BILLING_CYCLE_MISSING");
    // Preview does not need the mandatory cycle, only a rate.
    assertThat(V2Fixture.code(preview(month))).isEqualTo("VEHICLE_FEE_RATE_MISSING");

    f().cycle(month, month.plusDays(10));
    ResponseEntity<JsonNode> noRate = confirm(month);
    assertThat(noRate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(noRate)).isEqualTo("VEHICLE_FEE_RATE_MISSING");
    assertThat(preview(month).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(jdbc.queryForObject("SELECT parking_confirmed_at IS NULL FROM billing_cycle WHERE billing_month = ?",
        Boolean.class, month)).isTrue();

    // Only motorcycles are registered, so no car rate is needed (FR-V2-003 stays data-driven).
    f().rate("MOTORCYCLE_PARKING", MOTORCYCLE, month, month.plusMonths(1));
    assertThat(confirm(month).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(charges(month).get("items")).hasSize(1);

    assertThat(preview(month.plusDays(1)).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(confirm(month.plusDays(2)).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void previewsOwnerlessApartmentsWithAWarningButBlocksConfirmation() {
    LocalDate month = month(5);
    Home owned = f().home(since, true);
    Home ownerless = f().home(since, false);
    f().register(plate("A"), "MOTORCYCLE", owned.householdId(), registered);
    f().register(plate("B"), "MOTORCYCLE", ownerless.householdId(), registered);
    rates(month);
    f().cycle(month, month.plusDays(10));

    ResponseEntity<JsonNode> previewed = preview(month);
    assertThat(previewed.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode body = previewed.getBody();
    assertThat(body.get("items")).hasSize(2);
    assertThat(body.get("vehicleCount").asInt()).isEqualTo(2);
    assertThat(body.get("totalAmountDue").asLong()).isEqualTo(2 * MOTORCYCLE);
    assertThat(body.get("warnings")).hasSize(1);
    assertThat(body.get("warnings").get(0).get("code").asText()).isEqualTo("APARTMENT_WITHOUT_OWNER");
    assertThat(body.get("warnings").get(0).get("apartmentId").asText()).isEqualTo(ownerless.apartmentId().toString());
    long withoutOwner = 0;
    for (JsonNode item : body.get("items")) {
      if (!item.has("ownerPersonId")) withoutOwner++;
    }
    assertThat(withoutOwner).isEqualTo(1);
    ResponseEntity<JsonNode> blocked = confirm(month);
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(blocked)).isEqualTo("APARTMENT_WITHOUT_OWNER");
    assertThat(charges(month).get("items")).isEmpty();
    assertThat(jdbc.queryForObject("SELECT parking_confirmed_at IS NULL FROM billing_cycle WHERE billing_month = ?",
        Boolean.class, month)).isTrue();
  }

  @Test
  void anOccupancyCannotBeShortenedBelowARegistrationAndAZeroVehicleMonthStillConfirms() {
    LocalDate month = month(6);
    Home home = f().home(since, true);
    f().register(plate("G"), "MOTORCYCLE", home.householdId(), registered);
    // The temporal foreign key keeps every registration inside an occupancy of its household.
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update("""
        UPDATE household_occupancy SET valid_period = daterange(lower(valid_period), CAST(? AS date), '[)')
        WHERE household_id = ?
        """, LocalDate.now().minusDays(1), home.householdId()))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);

    // Once the vehicle is deregistered the month has no billable vehicle, yet it confirms and is marked.
    String id = vehicleId(plate("G"));
    assertThat(f().post("/api/v1/vehicles/" + id + "/deregister", Map.of("effectiveTo", registered.plusDays(1).toString()))
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    // Only this fixture's vehicles are guaranteed absent, so the far-future month is billed on its own.
    f().cycle(month, month.plusDays(10));
    ResponseEntity<JsonNode> zero = confirm(month);
    assertThat(zero.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(zero.getBody().get("chargeCount").asLong()).isZero();
    assertThat(zero.getBody().get("totalAmountDue").asLong()).isZero();
    assertThat(confirm(month).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(jdbc.queryForObject("SELECT parking_confirmed_at IS NOT NULL FROM billing_cycle WHERE billing_month = ?",
        Boolean.class, month)).isTrue();
  }

  @Test
  void keepsEachMonthsRateAndSkipsEndedRegistrationsWithoutProration() {
    LocalDate march = month(3);
    LocalDate april = month(4);
    LocalDate may = month(5);
    Home home = f().home(since, true);
    String stays = plate("S");
    String leavesBefore = plate("L");
    String leavesMidApril = plate("P");
    f().register(stays, "MOTORCYCLE", home.householdId(), registered);
    f().register(leavesBefore, "MOTORCYCLE", home.householdId(), registered);
    f().register(leavesMidApril, "MOTORCYCLE", home.householdId(), registered);
    f().rate("MOTORCYCLE_PARKING", 70_000, march, april);
    f().rate("MOTORCYCLE_PARKING", 80_000, april, may.plusMonths(1));
    for (LocalDate m : List.of(march, april, may)) f().cycle(m, m.plusDays(10));

    // L ends exactly on 1 April (first day outside the period), P ends mid April.
    String leavesBeforeId = vehicleId(leavesBefore);
    assertThat(f().post("/api/v1/vehicles/" + leavesBeforeId + "/deregister",
        Map.of("effectiveTo", april.toString())).getStatusCode()).isEqualTo(HttpStatus.OK);
    String leavesMidId = vehicleId(leavesMidApril);
    assertThat(f().post("/api/v1/vehicles/" + leavesMidId + "/deregister",
        Map.of("effectiveTo", april.plusDays(14).toString())).getStatusCode()).isEqualTo(HttpStatus.OK);

    assertThat(confirm(march).getBody().get("chargeCount").asLong()).isEqualTo(3);
    ResponseEntity<JsonNode> aprilBatch = confirm(april);
    assertThat(aprilBatch.getBody().get("chargeCount").asLong()).isEqualTo(2);
    assertThat(aprilBatch.getBody().get("totalAmountDue").asLong()).isEqualTo(2 * 80_000);
    ResponseEntity<JsonNode> mayBatch = confirm(may);
    assertThat(mayBatch.getBody().get("chargeCount").asLong()).isEqualTo(1);

    // March keeps the old rate even though April uses a new one.
    for (JsonNode item : charges(march).get("items")) {
      assertThat(item.get("amountDue").asLong()).isEqualTo(70_000);
    }
    // P is billed the full month of April although it left on the 15th.
    for (JsonNode item : charges(april).get("items")) {
      if (item.get("plateNumber").asText().equals(leavesMidApril)) {
        assertThat(item.get("amountDue").asLong()).isEqualTo(80_000);
      }
    }
    assertThat(charges(april).toString()).contains(leavesMidApril);
    assertThat(charges(april).toString()).doesNotContain(leavesBefore);
    assertThat(charges(may).get("items")).hasSize(1);
    assertThat(charges(may).get("items").get(0).get("plateNumber").asText()).isEqualTo(stays);
  }

  private String vehicleId(String plateNumber) {
    return jdbc.queryForObject("SELECT id FROM vehicle WHERE plate_number = ?", String.class, plateNumber);
  }

  @Test
  void voidsAndReplacesAChargeAtomicallyAndIdempotentlyAndProtectsPaidCharges() {
    LocalDate month = month(7);
    Home home = f().home(since, true);
    f().register(plate("V"), "MOTORCYCLE", home.householdId(), registered);
    f().rate("MOTORCYCLE_PARKING", MOTORCYCLE, month, month.plusMonths(1));
    f().cycle(month, month.plusDays(10));
    confirm(month);
    String id = chargeId(month, plate("V"));

    assertThat(f().post("/api/v1/parking-charges/" + id + "/void", Map.of("reason", "  ")).getStatusCode())
        .isIn(HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_REQUEST);
    ResponseEntity<JsonNode> voided = f().post("/api/v1/parking-charges/" + id + "/void",
        Map.of("reason", "Registered by mistake"));
    assertThat(voided.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(voided.getBody().get("lifecycleStatus").asText()).isEqualTo("VOID");
    assertThat(voided.getBody().get("voidReason").asText()).isEqualTo("Registered by mistake");
    assertThat(V2Fixture.code(f().post("/api/v1/parking-charges/" + id + "/void", Map.of("reason", "again"))))
        .isEqualTo("PARKING_CHARGE_STATE_CONFLICT");

    // A voided charge cannot be paid.
    ResponseEntity<JsonNode> unpayable = pay(id, 1000);
    assertThat(unpayable.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(unpayable)).isEqualTo("CHARGE_NOT_PAYABLE");

    // A voided charge without replacement is followed by a linked replacement, once.
    ResponseEntity<JsonNode> replacement = f().post("/api/v1/parking-charges/" + id + "/replace",
        Map.of("reason", "Recreate"));
    assertThat(replacement.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(replacement.getBody().get("replacesChargeId").asText()).isEqualTo(id);
    assertThat(replacement.getBody().get("lifecycleStatus").asText()).isEqualTo("ACTIVE");
    String replacementId = replacement.getBody().get("id").asText();
    ResponseEntity<JsonNode> retry = f().post("/api/v1/parking-charges/" + id + "/replace", Map.of("reason", "Recreate"));
    assertThat(retry.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(retry.getBody().get("id").asText()).isEqualTo(replacementId);
    // Confirming the month again must not bill the registration a second time.
    assertThat(confirm(month).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(f().get("/api/v1/parking-charges?billingMonth=" + month + "&status=ACTIVE").getBody()
        .get("items")).hasSize(1);

    // An ACTIVE charge is voided and replaced in one call, using the rate valid on the first day.
    ResponseEntity<JsonNode> swapped = f().post("/api/v1/parking-charges/" + replacementId + "/replace",
        Map.of("reason", "Owner changed"));
    assertThat(swapped.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    String swappedId = swapped.getBody().get("id").asText();
    assertThat(swapped.getBody().get("replacesChargeId").asText()).isEqualTo(replacementId);
    assertThat(jdbc.queryForObject("SELECT lifecycle_status FROM parking_charge WHERE id = ?::uuid", String.class,
        replacementId)).isEqualTo("VOID");
    assertThat(f().get("/api/v1/parking-charges?billingMonth=" + month + "&status=ACTIVE").getBody()
        .get("items")).hasSize(1);
    assertThat(f().post("/api/v1/parking-charges/" + replacementId + "/replace", Map.of("reason", "Owner changed"))
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(f().post("/api/v1/parking-charges/" + UUID.randomUUID() + "/replace", Map.of("reason", "x"))
        .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

    assertThat(pay(swappedId, 1000).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    ResponseEntity<JsonNode> blocked = f().post("/api/v1/parking-charges/" + swappedId + "/void",
        Map.of("reason", "Too late"));
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(blocked)).isEqualTo("PARKING_CHARGE_STATE_CONFLICT");
    ResponseEntity<JsonNode> blockedReplace = f().post("/api/v1/parking-charges/" + swappedId + "/replace",
        Map.of("reason", "Too late"));
    assertThat(V2Fixture.code(blockedReplace)).isEqualTo("PARKING_CHARGE_STATE_CONFLICT");
    assertThat(jdbc.queryForObject("SELECT lifecycle_status FROM parking_charge WHERE id = ?::uuid", String.class,
        swappedId)).isEqualTo("ACTIVE");
  }

  private ResponseEntity<JsonNode> pay(String parkingChargeId, long amount) {
    return f().post("/api/v1/payment-receipts", Map.of("totalAmount", amount, "paymentMethod", "CASH",
        "payerName", "Parking Payer", "allocations",
        List.of(Map.of("parkingChargeId", parkingChargeId, "amount", amount))));
  }

  @Test
  void collectsPartialPaymentsReversesThemAndReportsStatistics() {
    LocalDate month = month(8);
    Home home = f().home(since, true);
    f().register(plate("K"), "MOTORCYCLE", home.householdId(), registered);
    f().register(plate("Q"), "CAR", home.householdId(), registered);
    rates(month);
    f().cycle(month, month.plusDays(10));
    confirm(month);
    String motorbike = chargeId(month, plate("K"));

    JsonNode first = pay(motorbike, 30_000).getBody();
    assertThat(first.get("allocations").get(0).get("chargeFamily").asText()).isEqualTo("PARKING");
    assertThat(first.get("allocations").get(0).get("vehicleFeeCode").asText()).isEqualTo("MOTORCYCLE_PARKING");
    assertThat(first.get("allocations").get(0).get("serviceMonth").asText()).isEqualTo(month.toString());
    assertThat(first.get("allocations").get(0).get("vehicleRegistrationId").asText()).isNotBlank();
    assertThat(first.get("allocations").get(0).get("parkingChargeId").asText()).isEqualTo(motorbike);
    assertThat(first.get("allocations").get(0).get("apartmentCode").asText()).isEqualTo(home.apartmentCode());
    assertThat(first.get("allocations").get(0).has("feeCode")).isFalse();
    JsonNode partial = charge(month, motorbike);
    assertThat(partial.get("paymentStatus").asText()).isEqualTo("PARTIALLY_PAID");
    assertThat(partial.get("outstandingAmount").asLong()).isEqualTo(40_000);

    ResponseEntity<JsonNode> over = pay(motorbike, 40_001);
    assertThat(over.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(over)).isEqualTo("ALLOCATION_EXCEEDS_OUTSTANDING");
    JsonNode second = pay(motorbike, 40_000).getBody();
    assertThat(charge(month, motorbike).get("paymentStatus").asText()).isEqualTo("PAID");

    JsonNode stats = f().get("/api/v1/statistics/parking-fees?monthFrom=" + month + "&monthTo=" + month).getBody();
    assertThat(stats.get("items")).hasSize(2);
    assertThat(stats.get("totals").get("amountDue").asLong()).isEqualTo(MOTORCYCLE + CAR);
    assertThat(stats.get("totals").get("netCollected").asLong()).isEqualTo(MOTORCYCLE);
    assertThat(stats.get("totals").get("outstanding").asLong()).isEqualTo(CAR);
    assertThat(stats.get("totals").get("collectionRate").decimalValue().doubleValue())
        .isEqualTo((double) MOTORCYCLE / (MOTORCYCLE + CAR), org.assertj.core.data.Offset.offset(0.0001));

    // Reversing one receipt removes only its net amount.
    assertThat(f().post("/api/v1/payment-receipts/" + second.get("id").asText() + "/reverse",
        Map.of("reason", "Wrong payer")).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(charge(month, motorbike).get("outstandingAmount").asLong()).isEqualTo(40_000);
    JsonNode after = f().get("/api/v1/statistics/parking-fees?monthFrom=" + month + "&monthTo=" + month
        + "&feeCode=MOTORCYCLE_PARKING").getBody();
    assertThat(after.get("items")).hasSize(1);
    assertThat(after.get("totals").get("netCollected").asLong()).isEqualTo(30_000);

    assertThat(stats.get("items").get(0).get("serviceMonth").asText()).isEqualTo(month.toString());
    assertThat(f().get("/api/v1/statistics/parking-fees?monthFrom=" + month.plusDays(1)).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(f().get("/api/v1/statistics/parking-fees?feeCode=BUS").getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(f().get("/api/v1/statistics/parking-fees?monthFrom=" + month.plusMonths(1) + "&monthTo=" + month)
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    JsonNode empty = f().get("/api/v1/statistics/parking-fees?monthFrom=" + month.plusMonths(6)
        + "&monthTo=" + month.plusMonths(6)).getBody();
    assertThat(empty.get("items")).isEmpty();
    assertThat(empty.get("totals").get("collectionRate").isNull()).isTrue();
  }

  @Test
  void concurrentConfirmationsCreateExactlyOneBatch() throws Exception {
    LocalDate month = month(9);
    Home home = f().home(since, true);
    f().register(plate("X"), "MOTORCYCLE", home.householdId(), registered);
    f().register(plate("Y"), "MOTORCYCLE", home.householdId(), registered);
    f().rate("MOTORCYCLE_PARKING", MOTORCYCLE, month, month.plusMonths(1));
    f().cycle(month, month.plusDays(10));

    int threads = 5;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<HttpStatus>> results = new ArrayList<>();
    for (int i = 0; i < threads; i++) {
      Callable<HttpStatus> task = () -> {
        start.await();
        return (HttpStatus) confirm(month).getStatusCode();
      };
      results.add(pool.submit(task));
    }
    start.countDown();
    int created = 0;
    int ok = 0;
    for (Future<HttpStatus> result : results) {
      HttpStatus status = result.get();
      if (status == HttpStatus.CREATED) created++;
      else if (status == HttpStatus.OK) ok++;
    }
    pool.shutdown();

    assertThat(created).isEqualTo(1);
    assertThat(ok).isEqualTo(threads - 1);
    assertThat(charges(month).get("items")).hasSize(2);
  }

  @Test
  void managesEffectiveDatedRatesWithoutOverlap() {
    LocalDate from = month(2);
    JsonNode open = f().rate("CAR_PARKING", CAR, from, null);
    assertThat(open.has("effectiveTo")).isFalse();

    ResponseEntity<JsonNode> overlap = f().post("/api/v1/vehicle-fee-rates", Map.of("feeCode", "CAR_PARKING",
        "rateVndPerVehicle", 1_300_000, "effectiveFrom", from.plusMonths(3).toString()));
    assertThat(overlap.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(overlap)).isEqualTo("VEHICLE_FEE_RATE_OVERLAP");

    String id = open.get("id").asText();
    assertThat(f().post("/api/v1/vehicle-fee-rates/" + id + "/close", Map.of("effectiveTo", from.toString()))
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<JsonNode> closed = f().post("/api/v1/vehicle-fee-rates/" + id + "/close",
        Map.of("effectiveTo", from.plusMonths(4).toString()));
    assertThat(closed.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(closed.getBody().get("effectiveTo").asText()).isEqualTo(from.plusMonths(4).toString());
    assertThat(V2Fixture.code(f().post("/api/v1/vehicle-fee-rates/" + id + "/close",
        Map.of("effectiveTo", from.plusMonths(5).toString())))).isEqualTo("VEHICLE_FEE_RATE_ALREADY_CLOSED");
    assertThat(f().post("/api/v1/vehicle-fee-rates/" + UUID.randomUUID() + "/close",
        Map.of("effectiveTo", from.plusMonths(5).toString())).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

    f().rate("CAR_PARKING", 1_300_000, from.plusMonths(4), null);
    JsonNode effective = f().get("/api/v1/vehicle-fee-rates?feeCode=CAR_PARKING&effectiveMonth="
        + from.plusMonths(5) + "&size=50").getBody();
    assertThat(effective.get("items")).hasSize(1);
    assertThat(effective.get("items").get(0).get("rateVndPerVehicle").asLong()).isEqualTo(1_300_000);

    assertThat(f().post("/api/v1/vehicle-fee-rates", Map.of("feeCode", "CAR_PARKING", "rateVndPerVehicle", 0,
        "effectiveFrom", from.toString())).getStatusCode()).isIn(HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_REQUEST);
    assertThat(f().post("/api/v1/vehicle-fee-rates", Map.of("feeCode", "BUS", "rateVndPerVehicle", 1,
        "effectiveFrom", from.toString())).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(f().post("/api/v1/vehicle-fee-rates", Map.of("feeCode", "CAR_PARKING", "rateVndPerVehicle", 1,
        "effectiveFrom", from.plusDays(1).toString())).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }
}
