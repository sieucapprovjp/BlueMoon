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
    return f().post("/api/v1/parking-charges", Map.of("month", month.toString()));
  }

  private JsonNode charges(LocalDate month) {
    return f().get("/api/v1/parking-charges?billingMonth=" + month + "&size=100").getBody();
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

    JsonNode preview = f().get("/api/v1/parking-charges/preview?month=" + month).getBody();
    assertThat(preview.get("items")).hasSize(3);
    assertThat(preview.get("warnings")).isEmpty();
    assertThat(preview.get("rates")).hasSize(2);
    long previewTotal = 0;
    for (JsonNode total : preview.get("totals")) previewTotal += total.get("totalAmount").asLong();
    assertThat(previewTotal).isEqualTo(2 * MOTORCYCLE + CAR);
    for (JsonNode item : preview.get("items")) {
      assertThat(item.get("amountDue").asLong()).isEqualTo(item.get("rateVndPerVehicle").asLong());
    }
    // A preview stores nothing.
    assertThat(charges(month).get("items")).isEmpty();

    ResponseEntity<JsonNode> created = confirm(month);
    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(created.getBody().get("chargeCount").asLong()).isEqualTo(3);
    assertThat(created.getBody().get("totalAmountDue").asLong()).isEqualTo(2 * MOTORCYCLE + CAR);
    assertThat(created.getBody().get("dueDate").asText()).isEqualTo(month.plusDays(14).toString());

    // Confirming again returns the existing batch and never double-charges.
    ResponseEntity<JsonNode> repeat = confirm(month);
    assertThat(repeat.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(repeat.getBody().get("chargeCount").asLong()).isEqualTo(3);
    assertThat(charges(month).get("items")).hasSize(3);

    JsonNode charge = charges(month).get("items").get(0);
    assertThat(charge.get("paymentStatus").asText()).isEqualTo("UNPAID");
    assertThat(charge.get("outstandingAmount").asLong()).isEqualTo(charge.get("amountDue").asLong());
    assertThat(charge.get("ownerPersonId").asText()).isNotBlank();
    assertThat(f().get("/api/v1/parking-charges/" + charge.get("id").asText()).getStatusCode())
        .isEqualTo(HttpStatus.OK);
    assertThat(f().get("/api/v1/parking-charges/" + UUID.randomUUID()).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(f().get("/api/v1/parking-charges?billingMonth=" + month + "&feeCode=CAR_PARKING")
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
    assertThat(V2Fixture.code(noCycle)).isEqualTo("BILLING_CYCLE_NOT_CONFIRMED");

    f().cycle(month, month.plusDays(10));
    ResponseEntity<JsonNode> noRate = confirm(month);
    assertThat(noRate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(noRate)).isEqualTo("PARKING_RATE_MISSING");
    assertThat(f().get("/api/v1/parking-charges/preview?month=" + month).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);

    // Only motorcycles are registered, so no car rate is needed (FR-V2-003 stays data-driven).
    f().rate("MOTORCYCLE_PARKING", MOTORCYCLE, month, month.plusMonths(1));
    assertThat(confirm(month).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(charges(month).get("items")).hasSize(1);

    assertThat(f().get("/api/v1/parking-charges/preview?month=" + month.plusDays(1)).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(confirm(month.plusDays(2)).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void blocksConfirmationForOwnerlessApartmentsAndWarnsInThePreview() {
    LocalDate month = month(5);
    Home owned = f().home(since, true);
    Home ownerless = f().home(since, false);
    f().register(plate("A"), "MOTORCYCLE", owned.householdId(), registered);
    f().register(plate("B"), "MOTORCYCLE", ownerless.householdId(), registered);
    rates(month);
    f().cycle(month, month.plusDays(10));

    JsonNode preview = f().get("/api/v1/parking-charges/preview?month=" + month).getBody();
    assertThat(preview.get("items")).hasSize(1);
    assertThat(preview.get("warnings")).hasSize(1);
    assertThat(preview.get("warnings").get(0).get("code").asText()).isEqualTo("APARTMENT_WITHOUT_OWNER");
    assertThat(preview.get("warnings").get(0).get("plateNumber").asText()).isEqualTo(plate("B"));

    ResponseEntity<JsonNode> blocked = confirm(month);
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(blocked)).isEqualTo("APARTMENT_WITHOUT_OWNER");
    assertThat(charges(month).get("items")).isEmpty();
  }

  @Test
  void blocksConfirmationWhenTheHouseholdNoLongerOccupiesAnApartment() {
    LocalDate month = month(6);
    Home home = f().home(since, true);
    f().register(plate("G"), "MOTORCYCLE", home.householdId(), registered);
    // The occupancy ends before the billed month, but the registration is still open.
    jdbc.update("""
        UPDATE household_occupancy SET valid_period = daterange(lower(valid_period), CAST(? AS date), '[)')
        WHERE household_id = ?
        """, LocalDate.now().minusDays(1), home.householdId());
    rates(month);
    f().cycle(month, month.plusDays(10));

    JsonNode preview = f().get("/api/v1/parking-charges/preview?month=" + month).getBody();
    assertThat(preview.get("items")).isEmpty();
    assertThat(preview.get("warnings").get(0).get("code").asText()).isEqualTo("HOUSEHOLD_WITHOUT_OCCUPANCY");
    ResponseEntity<JsonNode> blocked = confirm(month);
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(blocked)).isEqualTo("HOUSEHOLD_WITHOUT_OCCUPANCY");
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
        Map.of("endDate", april.toString())).getStatusCode()).isEqualTo(HttpStatus.OK);
    String leavesMidId = vehicleId(leavesMidApril);
    assertThat(f().post("/api/v1/vehicles/" + leavesMidId + "/deregister",
        Map.of("endDate", april.plusDays(14).toString())).getStatusCode()).isEqualTo(HttpStatus.OK);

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
    JsonNode mid = f().get("/api/v1/parking-charges/" + chargeId(april, leavesMidApril)).getBody();
    assertThat(mid.get("amountDue").asLong()).isEqualTo(80_000);
    assertThat(charges(april).toString()).doesNotContain(leavesBefore);
    assertThat(charges(may).get("items")).hasSize(1);
    assertThat(charges(may).get("items").get(0).get("plateNumber").asText()).isEqualTo(stays);
  }

  private String vehicleId(String plateNumber) {
    return f().get("/api/v1/vehicles?plate=" + plateNumber).getBody().get("items").get(0).get("id").asText();
  }

  @Test
  void voidsAndReplacesAChargeOnceAndProtectsPaidCharges() {
    LocalDate month = month(7);
    Home home = f().home(since, true);
    f().register(plate("V"), "MOTORCYCLE", home.householdId(), registered);
    f().rate("MOTORCYCLE_PARKING", MOTORCYCLE, month, month.plusMonths(1));
    f().cycle(month, month.plusDays(10));
    confirm(month);
    String id = chargeId(month, plate("V"));

    assertThat(f().post("/api/v1/parking-charges/" + id + "/replacement", Map.of()).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
    assertThat(f().post("/api/v1/parking-charges/" + id + "/void", Map.of("reason", "  ")).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<JsonNode> voided = f().post("/api/v1/parking-charges/" + id + "/void",
        Map.of("reason", "Registered by mistake"));
    assertThat(voided.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(voided.getBody().get("lifecycleStatus").asText()).isEqualTo("VOID");
    assertThat(V2Fixture.code(f().post("/api/v1/parking-charges/" + id + "/void", Map.of("reason", "again"))))
        .isEqualTo("CHARGE_ALREADY_VOID");

    // A voided charge cannot be paid.
    ResponseEntity<JsonNode> unpayable = pay(id, 1000);
    assertThat(unpayable.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(unpayable)).isEqualTo("CHARGE_NOT_PAYABLE");

    ResponseEntity<JsonNode> replacement = f().post("/api/v1/parking-charges/" + id + "/replacement", Map.of());
    assertThat(replacement.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(replacement.getBody().get("replacesChargeId").asText()).isEqualTo(id);
    assertThat(replacement.getBody().get("lifecycleStatus").asText()).isEqualTo("ACTIVE");
    assertThat(V2Fixture.code(f().post("/api/v1/parking-charges/" + id + "/replacement", Map.of())))
        .isEqualTo("CHARGE_ALREADY_REPLACED");
    // Confirming the month again must not bill the registration a second time.
    assertThat(confirm(month).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(f().get("/api/v1/parking-charges?billingMonth=" + month + "&status=ACTIVE").getBody()
        .get("items")).hasSize(1);

    String replacementId = replacement.getBody().get("id").asText();
    assertThat(pay(replacementId, 1000).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    ResponseEntity<JsonNode> blocked = f().post("/api/v1/parking-charges/" + replacementId + "/void",
        Map.of("reason", "Too late"));
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(blocked)).isEqualTo("CHARGE_HAS_EFFECTIVE_ALLOCATION");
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
    assertThat(first.get("allocations").get(0).get("chargeCode").asText()).isEqualTo("MOTORCYCLE_PARKING");
    assertThat(first.get("allocations").get(0).get("parkingChargeId").asText()).isEqualTo(motorbike);
    assertThat(first.get("allocations").get(0).get("apartmentCode").asText()).isEqualTo(home.apartmentCode());
    assertThat(first.get("allocations").get(0).has("feeCode")).isFalse();
    JsonNode partial = f().get("/api/v1/parking-charges/" + motorbike).getBody();
    assertThat(partial.get("paymentStatus").asText()).isEqualTo("PARTIALLY_PAID");
    assertThat(partial.get("outstandingAmount").asLong()).isEqualTo(40_000);

    ResponseEntity<JsonNode> over = pay(motorbike, 40_001);
    assertThat(over.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(over)).isEqualTo("ALLOCATION_EXCEEDS_OUTSTANDING");
    JsonNode second = pay(motorbike, 40_000).getBody();
    assertThat(f().get("/api/v1/parking-charges/" + motorbike).getBody().get("paymentStatus").asText())
        .isEqualTo("PAID");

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
    assertThat(f().get("/api/v1/parking-charges/" + motorbike).getBody().get("outstandingAmount").asLong())
        .isEqualTo(40_000);
    JsonNode after = f().get("/api/v1/statistics/parking-fees?monthFrom=" + month + "&monthTo=" + month
        + "&feeCode=MOTORCYCLE_PARKING").getBody();
    assertThat(after.get("items")).hasSize(1);
    assertThat(after.get("totals").get("netCollected").asLong()).isEqualTo(30_000);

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
