package vn.bluemoon.fee.utility;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

/** FR-V2-004/008/009/010 on real HTTP and PostgreSQL 18: notices, charges, payment, and statistics. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class UtilityChargeIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private V2Fixture fixture;
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);
  private final LocalDate since = LocalDate.now().minusDays(90);

  private V2Fixture f() {
    if (fixture == null) fixture = new V2Fixture(jdbc, http);
    return fixture;
  }

  @AfterEach
  void cleanUp() {
    if (fixture != null) fixture.cleanUp();
  }

  private Map<String, Object> notice(Home home, String type, LocalDate month, String provider, long amount) {
    Map<String, Object> body = new HashMap<>();
    body.put("apartmentId", home.apartmentId());
    body.put("utilityType", type);
    body.put("serviceMonth", month.toString());
    body.put("provider", provider);
    body.put("amountVnd", amount);
    body.put("dueDate", month.plusDays(20).toString());
    return body;
  }

  private ResponseEntity<JsonNode> create(Map<String, Object> body) {
    return f().post("/api/v1/utility-notices", body);
  }

  private ResponseEntity<JsonNode> pay(String utilityChargeId, long amount) {
    return f().post("/api/v1/payment-receipts", Map.of("totalAmount", amount, "paymentMethod", "BANK_TRANSFER",
        "payerName", "Utility Payer", "allocations",
        List.of(Map.of("utilityChargeId", utilityChargeId, "amount", amount))));
  }

  @Test
  void postsANoticeAsAnOwnerChargeAndListsBoth() {
    LocalDate month = LocalDate.of(year, 1, 1);
    Home home = f().home(since, true);
    Map<String, Object> body = notice(home, "ELECTRICITY", month, "  EVN HCMC  ", 1_250_000);
    body.put("providerReference", "INV-0042");
    body.put("readingFrom", 1200.5);
    body.put("readingTo", 1498.25);
    ResponseEntity<JsonNode> created = create(body);

    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    JsonNode notice = created.getBody();
    assertThat(notice.get("provider").asText()).isEqualTo("EVN HCMC");
    assertThat(notice.get("lifecycleStatus").asText()).isEqualTo("ACTIVE");
    assertThat(notice.get("readingTo").decimalValue().doubleValue()).isEqualTo(1498.25);
    assertThat(notice.get("apartmentCode").asText()).isEqualTo(home.apartmentCode());
    String chargeId = notice.get("chargeId").asText();

    JsonNode charge = f().get("/api/v1/utility-charges/" + chargeId).getBody();
    assertThat(charge.get("amountDue").asLong()).isEqualTo(1_250_000);
    assertThat(charge.get("ownerPersonId").asText()).isEqualTo(home.ownerId().toString());
    assertThat(charge.get("utilityType").asText()).isEqualTo("ELECTRICITY");
    assertThat(charge.get("serviceMonth").asText()).isEqualTo(month.toString());
    assertThat(charge.get("dueDate").asText()).isEqualTo(month.plusDays(20).toString());
    assertThat(charge.get("paymentStatus").asText()).isEqualTo("UNPAID");

    // The owner snapshot stays even when the apartment changes hands afterwards.
    UUID newOwner = f().person("V2 New Owner");
    jdbc.update("UPDATE apartment_ownership SET valid_period = daterange(lower(valid_period), CAST(? AS date), '[)') "
        + "WHERE apartment_id = ?", LocalDate.now(), home.apartmentId());
    jdbc.update("INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period) "
        + "VALUES (?, ?, daterange(CAST(? AS date), NULL, '[)'))", home.apartmentId(), newOwner, LocalDate.now());
    assertThat(f().get("/api/v1/utility-charges/" + chargeId).getBody().get("ownerPersonId").asText())
        .isEqualTo(home.ownerId().toString());

    assertThat(create(notice(home, "WATER", month, "Sawaco", 300_000)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(create(notice(home, "INTERNET", month, "FPT", 220_000)).getStatusCode()).isEqualTo(HttpStatus.CREATED);

    JsonNode notices = f().get("/api/v1/utility-notices?apartmentId=" + home.apartmentId() + "&sort=amountVnd,asc").getBody();
    assertThat(notices.get("totalElements").asLong()).isEqualTo(3);
    assertThat(notices.get("items").get(0).get("utilityType").asText()).isEqualTo("INTERNET");
    assertThat(f().get("/api/v1/utility-notices?apartmentId=" + home.apartmentId() + "&utilityType=WATER")
        .getBody().get("items")).hasSize(1);
    assertThat(f().get("/api/v1/utility-notices?apartmentId=" + home.apartmentId() + "&provider=evn")
        .getBody().get("items")).hasSize(1);
    assertThat(f().get("/api/v1/utility-charges?serviceMonth=" + month + "&apartmentId=" + home.apartmentId())
        .getBody().get("items")).hasSize(3);
    assertThat(f().get("/api/v1/utility-notices/" + notice.get("id").asText()).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(f().get("/api/v1/utility-notices/" + UUID.randomUUID()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(f().get("/api/v1/utility-charges/" + UUID.randomUUID()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void rejectsInvalidNotices() {
    LocalDate month = LocalDate.of(year, 2, 1);
    Home home = f().home(since, true);
    Home ownerless = f().home(since, false);

    assertThat(create(notice(home, "GAS", month, "X", 1000)).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(create(notice(home, "WATER", month.plusDays(3), "X", 1000)).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(create(notice(home, "WATER", month, "   ", 1000)).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(create(notice(home, "WATER", month, "X", 0)).getStatusCode())
        .isIn(HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_REQUEST);
    Map<String, Object> early = notice(home, "WATER", month, "X", 1000);
    early.put("dueDate", month.minusDays(1).toString());
    assertThat(create(early).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    Map<String, Object> missingApartment = notice(home, "WATER", month, "X", 1000);
    missingApartment.put("apartmentId", UUID.randomUUID());
    assertThat(create(missingApartment).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    ResponseEntity<JsonNode> noOwner = create(notice(ownerless, "WATER", month, "X", 1000));
    assertThat(noOwner.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(noOwner)).isEqualTo("APARTMENT_WITHOUT_OWNER");

    Map<String, Object> internetReadings = notice(home, "INTERNET", month, "FPT", 1000);
    internetReadings.put("readingFrom", 1);
    internetReadings.put("readingTo", 2);
    assertThat(create(internetReadings).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> oneReading = notice(home, "WATER", month, "X", 1000);
    oneReading.put("readingFrom", 5);
    assertThat(create(oneReading).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> backwards = notice(home, "WATER", month, "X", 1000);
    backwards.put("readingFrom", 10);
    backwards.put("readingTo", 9);
    assertThat(create(backwards).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> negative = notice(home, "WATER", month, "X", 1000);
    negative.put("readingFrom", -1);
    negative.put("readingTo", 9);
    assertThat(create(negative).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> fraction = notice(home, "WATER", month, "X", 1000);
    fraction.put("readingFrom", 1.0001);
    fraction.put("readingTo", 2);
    assertThat(create(fraction).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> unknown = notice(home, "WATER", month, "X", 1000);
    unknown.put("collectedBy", "x");
    assertThat(create(unknown).getStatusCode()).isIn(HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_REQUEST);

    assertThat(jdbc.queryForObject("SELECT count(*) FROM utility_notice WHERE apartment_id IN (?, ?)",
        Long.class, home.apartmentId(), ownerless.apartmentId())).isZero();
  }

  @Test
  void blocksDuplicateNoticesCaseInsensitivelyButAllowsOtherProvidersAndMonths() {
    LocalDate month = LocalDate.of(year, 3, 1);
    Home home = f().home(since, true);
    assertThat(create(notice(home, "WATER", month, "Sawaco", 100_000)).getStatusCode()).isEqualTo(HttpStatus.CREATED);

    ResponseEntity<JsonNode> duplicate = create(notice(home, "WATER", month, " sAWACO ", 100_000));
    assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(duplicate)).isEqualTo("UTILITY_NOTICE_DUPLICATE");

    assertThat(create(notice(home, "WATER", month, "Another Provider", 50_000)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(create(notice(home, "WATER", month.plusMonths(1), "Sawaco", 100_000)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(create(notice(home, "ELECTRICITY", month, "Sawaco", 100_000)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM utility_charge WHERE apartment_id = ?",
        Long.class, home.apartmentId())).isEqualTo(4);
  }

  @Test
  void concurrentIdenticalNoticesCreateOneCharge() throws Exception {
    LocalDate month = LocalDate.of(year, 4, 1);
    Home home = f().home(since, true);
    int threads = 5;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<HttpStatus>> results = new ArrayList<>();
    for (int i = 0; i < threads; i++) {
      results.add(pool.submit(() -> {
        start.await();
        return (HttpStatus) create(notice(home, "ELECTRICITY", month, "EVN", 700_000)).getStatusCode();
      }));
    }
    start.countDown();
    int created = 0;
    int conflicts = 0;
    for (Future<HttpStatus> result : results) {
      HttpStatus status = result.get();
      if (status == HttpStatus.CREATED) created++;
      else if (status == HttpStatus.CONFLICT) conflicts++;
    }
    pool.shutdown();

    assertThat(created).isEqualTo(1);
    assertThat(conflicts).isEqualTo(threads - 1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM utility_charge WHERE apartment_id = ?",
        Long.class, home.apartmentId())).isEqualTo(1);
  }

  @Test
  void voidsAndReplacesANoticeAndProtectsPaidCharges() {
    LocalDate month = LocalDate.of(year, 5, 1);
    Home home = f().home(since, true);
    JsonNode original = create(notice(home, "ELECTRICITY", month, "EVN", 900_000)).getBody();
    String noticeId = original.get("id").asText();
    String chargeId = original.get("chargeId").asText();

    Map<String, Object> early = notice(home, "ELECTRICITY", month, "EVN", 850_000);
    early.put("replacesNoticeId", noticeId);
    ResponseEntity<JsonNode> notVoid = create(early);
    assertThat(notVoid.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(notVoid)).isEqualTo("NOTICE_NOT_VOID");

    assertThat(f().post("/api/v1/utility-notices/" + noticeId + "/void", Map.of("reason", " ")).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<JsonNode> voided = f().post("/api/v1/utility-notices/" + noticeId + "/void",
        Map.of("reason", "Provider issued a corrected bill"));
    assertThat(voided.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(voided.getBody().get("lifecycleStatus").asText()).isEqualTo("VOID");
    assertThat(f().get("/api/v1/utility-charges/" + chargeId).getBody().get("lifecycleStatus").asText()).isEqualTo("VOID");
    assertThat(V2Fixture.code(f().post("/api/v1/utility-notices/" + noticeId + "/void", Map.of("reason", "again"))))
        .isEqualTo("CHARGE_ALREADY_VOID");
    assertThat(f().post("/api/v1/utility-notices/" + UUID.randomUUID() + "/void", Map.of("reason", "x"))
        .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(pay(chargeId, 1000).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

    Map<String, Object> wrongMonth = notice(home, "ELECTRICITY", month.plusMonths(1), "EVN", 850_000);
    wrongMonth.put("replacesNoticeId", noticeId);
    assertThat(create(wrongMonth).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> ghost = notice(home, "ELECTRICITY", month, "EVN", 850_000);
    ghost.put("replacesNoticeId", UUID.randomUUID());
    assertThat(create(ghost).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    Map<String, Object> corrected = notice(home, "ELECTRICITY", month, "EVN", 850_000);
    corrected.put("replacesNoticeId", noticeId);
    ResponseEntity<JsonNode> replacement = create(corrected);
    assertThat(replacement.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(replacement.getBody().get("replacesNoticeId").asText()).isEqualTo(noticeId);
    Map<String, Object> second = notice(home, "ELECTRICITY", month, "EVN", 800_000);
    second.put("replacesNoticeId", noticeId);
    ResponseEntity<JsonNode> again = create(second);
    assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(again)).isIn("NOTICE_ALREADY_REPLACED", "UTILITY_NOTICE_DUPLICATE");

    String newCharge = replacement.getBody().get("chargeId").asText();
    JsonNode receipt = pay(newCharge, 100_000).getBody();
    ResponseEntity<JsonNode> blocked = f().post("/api/v1/utility-notices/" + replacement.getBody().get("id").asText()
        + "/void", Map.of("reason", "Too late"));
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(blocked)).isEqualTo("CHARGE_HAS_EFFECTIVE_ALLOCATION");

    // A reversed receipt no longer blocks the void.
    assertThat(f().post("/api/v1/payment-receipts/" + receipt.get("id").asText() + "/reverse",
        Map.of("reason", "Wrong account")).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(f().post("/api/v1/utility-notices/" + replacement.getBody().get("id").asText() + "/void",
        Map.of("reason", "Cancelled")).getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  @Test
  void collectsUtilityAndParkingChargesInOneReceiptAndReportsStatistics() {
    LocalDate month = LocalDate.of(year, 6, 1);
    Home home = f().home(since, true);
    String electricity = create(notice(home, "ELECTRICITY", month, "EVN", 1_000_000)).getBody().get("chargeId").asText();
    String water = create(notice(home, "WATER", month, "Sawaco", 400_000)).getBody().get("chargeId").asText();
    create(notice(home, "INTERNET", month, "FPT", 200_000));

    // Parking charge in the same month, paid in the same receipt as an electricity instalment.
    f().register("U" + Math.abs(home.hashCode()) % 100000 + year, "MOTORCYCLE", home.householdId(),
        LocalDate.now().minusDays(10));
    f().rate("MOTORCYCLE_PARKING", 70_000, month, month.plusMonths(1));
    f().cycle(month, month.plusDays(10));
    assertThat(f().post("/api/v1/parking-charges", Map.of("month", month.toString())).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    String parking = f().get("/api/v1/parking-charges?billingMonth=" + month).getBody().get("items").get(0).get("id").asText();

    Map<String, Object> mixed = Map.of("totalAmount", 370_000, "paymentMethod", "CASH", "payerName", "Mixed Payer",
        "allocations", List.of(Map.of("utilityChargeId", electricity, "amount", 300_000),
            Map.of("parkingChargeId", parking, "amount", 70_000)));
    ResponseEntity<JsonNode> receipt = f().post("/api/v1/payment-receipts", mixed);
    assertThat(receipt.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(receipt.getBody().get("allocations")).hasSize(2);
    assertThat(receipt.getBody().get("allocations").toString()).contains("\"chargeFamily\":\"UTILITY\"",
        "\"chargeFamily\":\"PARKING\"", "ELECTRICITY", "MOTORCYCLE_PARKING");

    JsonNode charge = f().get("/api/v1/utility-charges/" + electricity).getBody();
    assertThat(charge.get("paymentStatus").asText()).isEqualTo("PARTIALLY_PAID");
    assertThat(charge.get("outstandingAmount").asLong()).isEqualTo(700_000);
    ResponseEntity<JsonNode> over = pay(electricity, 700_001);
    assertThat(over.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(over)).isEqualTo("ALLOCATION_EXCEEDS_OUTSTANDING");
    assertThat(pay(water, 400_000).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(f().get("/api/v1/utility-charges?serviceMonth=" + month + "&paymentStatus=PAID")
        .getBody().get("items")).hasSize(1);
    assertThat(f().get("/api/v1/utility-charges?serviceMonth=" + month + "&paymentStatus=UNPAID")
        .getBody().get("items")).hasSize(1);

    JsonNode stats = f().get("/api/v1/statistics/utility-charges?monthFrom=" + month + "&monthTo=" + month).getBody();
    assertThat(stats.get("items")).hasSize(3);
    assertThat(stats.get("totals").get("amountDue").asLong()).isEqualTo(1_600_000);
    assertThat(stats.get("totals").get("netCollected").asLong()).isEqualTo(700_000);
    assertThat(stats.get("totals").get("outstanding").asLong()).isEqualTo(900_000);

    // Reversing the mixed receipt restores both balances.
    assertThat(f().post("/api/v1/payment-receipts/" + receipt.getBody().get("id").asText() + "/reverse",
        Map.of("reason", "Cashier error")).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(f().get("/api/v1/utility-charges/" + electricity).getBody().get("outstandingAmount").asLong())
        .isEqualTo(1_000_000);
    assertThat(f().get("/api/v1/parking-charges/" + parking).getBody().get("outstandingAmount").asLong())
        .isEqualTo(70_000);
    JsonNode only = f().get("/api/v1/statistics/utility-charges?monthFrom=" + month + "&monthTo=" + month
        + "&utilityType=WATER").getBody();
    assertThat(only.get("items")).hasSize(1);
    assertThat(only.get("totals").get("collectionRate").decimalValue().doubleValue()).isEqualTo(1.0);

    assertThat(f().get("/api/v1/statistics/utility-charges?utilityType=GAS").getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void rejectsReceiptLinesWithNoChargeOrMoreThanOneChargeId() {
    LocalDate month = LocalDate.of(year, 7, 1);
    Home home = f().home(since, true);
    String charge = create(notice(home, "WATER", month, "Sawaco", 100_000)).getBody().get("chargeId").asText();

    Map<String, Object> neither = Map.of("totalAmount", 1000, "paymentMethod", "CASH", "payerName", "X",
        "allocations", List.of(Map.of("amount", 1000)));
    assertThat(f().post("/api/v1/payment-receipts", neither).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> both = Map.of("totalAmount", 1000, "paymentMethod", "CASH", "payerName", "X",
        "allocations", List.of(Map.of("amount", 1000, "utilityChargeId", charge, "parkingChargeId", charge)));
    assertThat(f().post("/api/v1/payment-receipts", both).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> unknown = Map.of("totalAmount", 1000, "paymentMethod", "CASH", "payerName", "X",
        "allocations", List.of(Map.of("amount", 1000, "parkingChargeId", charge)));
    assertThat(f().post("/api/v1/payment-receipts", unknown).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(f().get("/api/v1/utility-charges/" + charge).getBody().get("paidAmount").asLong()).isZero();
  }
}
