package vn.bluemoon.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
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

/**
 * One continuous v2.0 story on real PostgreSQL, driven only through the HTTP API: vehicles and rates (a car
 * stays blocked until its rate is configured, FR-V2-003), the mandatory cycle, parking confirmation, utility
 * notices, one receipt across all three charge families, its reversal, and the void/replace lifecycles.
 * Rate amounts are test data only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class ParkingUtilityFlowIT {
  private static final long MOTORCYCLE = 70_000;
  private static final long CAR = 1_200_000;

  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private V2Fixture fixture;
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);
  private final String tag = Integer.toString(ThreadLocalRandom.current().nextInt(100000, 999999));
  private final LocalDate month = LocalDate.of(year, 8, 1);
  private final List<UUID> feeRates = new java.util.ArrayList<>();
  private UUID apartment;

  private V2Fixture f() {
    if (fixture == null) fixture = new V2Fixture(jdbc, http);
    return fixture;
  }

  @AfterEach
  void cleanUp() {
    // Receipts must go first: they reference the mandatory charges that the cycle generated.
    if (apartment != null) {
      List<UUID> receipts = jdbc.queryForList("""
          SELECT DISTINCT payment_receipt_id FROM payment_allocation
          WHERE mandatory_charge_id IN (SELECT id FROM mandatory_charge WHERE apartment_id = ?)
          """, UUID.class, apartment);
      for (UUID receipt : receipts) {
        jdbc.update("DELETE FROM payment_receipt_reversal WHERE payment_receipt_id = ?", receipt);
        jdbc.update("DELETE FROM payment_allocation WHERE payment_receipt_id = ?", receipt);
        jdbc.update("DELETE FROM payment_receipt WHERE id = ?", receipt);
      }
    }
    jdbc.update("DELETE FROM mandatory_charge WHERE billing_cycle_id IN "
        + "(SELECT id FROM billing_cycle WHERE billing_month = ?)", month);
    if (fixture != null) fixture.cleanUp();
    jdbc.update("DELETE FROM billing_cycle WHERE billing_month = ?", month);
    for (UUID id : feeRates) jdbc.update("DELETE FROM fee_rate WHERE id = ?", id);
  }

  private void mandatoryRates() {
    for (Object[] rate : new Object[][] {{"SERVICE_FEE", 2505}, {"MANAGEMENT_FEE", 7000}}) {
      feeRates.add(jdbc.queryForObject("""
          INSERT INTO fee_rate (fee_code, rate_vnd_per_square_meter, valid_months)
          VALUES (?, ?, daterange(?, ?, '[)')) RETURNING id
          """, UUID.class, rate[0], rate[1], month, month.plusMonths(1)));
    }
  }

  private JsonNode first(String path, String field, String value) {
    for (JsonNode item : f().get(path).getBody().get("items")) {
      if (item.get(field).asText().equals(value)) return item;
    }
    throw new AssertionError("No item with " + field + "=" + value + " at " + path);
  }

  private JsonNode parking(String plate) {
    return first("/api/v1/parking-charges?billingMonth=" + month + "&apartmentId=" + apartment + "&size=100",
        "plateNumber", plate);
  }

  private JsonNode parkingById(String id) {
    return first("/api/v1/parking-charges?billingMonth=" + month + "&apartmentId=" + apartment + "&size=100",
        "id", id);
  }

  private JsonNode utility(String id) {
    return first("/api/v1/utility-charges?serviceMonth=" + month + "&apartmentId=" + apartment + "&size=100",
        "id", id);
  }

  private JsonNode mandatory(String id) {
    return first("/api/v1/mandatory-charges?billingMonth=" + month + "&size=100", "id", id);
  }

  private Map<String, Object> notice(String type, String provider, long amount) {
    Map<String, Object> body = new HashMap<>();
    body.put("apartmentId", apartment);
    body.put("utilityType", type);
    body.put("serviceMonth", month.toString());
    body.put("provider", provider);
    body.put("amount", amount);
    if (!"INTERNET".equals(type)) {
      body.put("readingFrom", 100);
      body.put("readingTo", 250);
    }
    return body;
  }

  @Test
  void runsVehiclesParkingUtilitiesAndOneReceiptAcrossAllThreeFeeFamilies() {
    Home home = f().home(LocalDate.now().minusDays(90), true);
    apartment = home.apartmentId();
    LocalDate registered = LocalDate.now().minusDays(20);
    String motorcyclePlate = "M" + tag;
    String carPlate = "C" + tag;
    assertThat(f().register(motorcyclePlate, "MOTORCYCLE", home.householdId(), registered).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    assertThat(f().register(carPlate, "CAR", home.householdId(), registered).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);

    // FR-V2-003: with no car rate configured nothing is guessed, and the whole month stays blocked.
    f().rate("MOTORCYCLE_PARKING", MOTORCYCLE, month, month.plusMonths(1));
    ResponseEntity<JsonNode> blocked = f().post("/api/v1/parking-charges/preview",
        Map.of("billingMonth", month.toString()));
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(blocked)).isEqualTo("VEHICLE_FEE_RATE_MISSING");

    f().rate("CAR_PARKING", CAR, month, month.plusMonths(1));
    ResponseEntity<JsonNode> preview = f().post("/api/v1/parking-charges/preview",
        Map.of("billingMonth", month.toString()));
    assertThat(preview.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(preview.getBody().get("totalAmountDue").asLong()).isEqualTo(MOTORCYCLE + CAR);

    // The mandatory cycle comes first; parking takes its due date and never changes it.
    mandatoryRates();
    LocalDate dueDate = month.plusDays(14);
    ResponseEntity<JsonNode> cycle = f().post("/api/v1/billing-cycles",
        Map.of("month", month.toString(), "dueDate", dueDate.toString()));
    assertThat(cycle.getStatusCode()).as(cycle.toString()).isEqualTo(HttpStatus.CREATED);
    ResponseEntity<JsonNode> confirmed = f().post("/api/v1/parking-charges/confirm",
        Map.of("billingMonth", month.toString()));
    assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(f().post("/api/v1/parking-charges/confirm", Map.of("billingMonth", month.toString()))
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode motorcycle = parking(motorcyclePlate);
    String motorcycleCharge = motorcycle.get("id").asText();
    assertThat(motorcycle.get("dueDate").asText()).isEqualTo(dueDate.toString());
    assertThat(motorcycle.get("ownerPersonId").asText()).isEqualTo(home.ownerId().toString());
    assertThat(parking(carPlate).get("amountDue").asLong()).isEqualTo(CAR);

    // Utility notices are posted independently of the cycle and each creates one owner charge.
    ResponseEntity<JsonNode> electricityNotice = f().post("/api/v1/utility-notices",
        notice("ELECTRICITY", "EVN", 850_000));
    assertThat(electricityNotice.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    String electricity = electricityNotice.getBody().get("utilityChargeId").asText();
    assertThat(f().post("/api/v1/utility-notices", notice("INTERNET", "FPT", 220_000)).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    assertThat(utility(electricity).get("ownerPersonId").asText()).isEqualTo(home.ownerId().toString());

    // One receipt collects a mandatory fee, a parking fee and a utility fee, each partly or fully.
    List<JsonNode> mandatoryCharges = new java.util.ArrayList<>();
    for (JsonNode item : f().get("/api/v1/mandatory-charges?billingMonth=" + month + "&size=100")
        .getBody().get("items")) {
      if (item.get("apartmentId").asText().equals(apartment.toString())) mandatoryCharges.add(item);
    }
    assertThat(mandatoryCharges).hasSize(2);
    String mandatoryId = mandatoryCharges.get(0).get("id").asText();
    long mandatoryDue = mandatoryCharges.get(0).get("amountDue").asLong();
    long mandatoryPart = 10_000;
    long electricityPart = 300_000;
    long total = mandatoryPart + MOTORCYCLE + electricityPart;
    ResponseEntity<JsonNode> receipt = f().post("/api/v1/payment-receipts", Map.of(
        "totalAmount", total, "paymentMethod", "CASH", "payerName", "Chủ hộ",
        "allocations", List.of(
            Map.of("mandatoryChargeId", mandatoryId, "amount", mandatoryPart),
            Map.of("parkingChargeId", motorcycleCharge, "amount", MOTORCYCLE),
            Map.of("utilityChargeId", electricity, "amount", electricityPart))));
    assertThat(receipt.getStatusCode()).as(receipt.toString()).isEqualTo(HttpStatus.CREATED);
    String receiptId = receipt.getBody().get("id").asText();
    assertThat(receipt.getBody().get("allocations")).hasSize(3);
    assertThat(receipt.getBody().get("allocations").toString())
        .contains("\"chargeFamily\":\"MANDATORY\"", "\"chargeFamily\":\"PARKING\"", "\"chargeFamily\":\"UTILITY\"");

    assertThat(mandatory(mandatoryId).get("paymentStatus").asText()).isEqualTo("PARTIALLY_PAID");
    assertThat(mandatory(mandatoryId).get("outstandingAmount").asLong()).isEqualTo(mandatoryDue - mandatoryPart);
    assertThat(parkingById(motorcycleCharge).get("paymentStatus").asText()).isEqualTo("PAID");
    assertThat(utility(electricity).get("outstandingAmount").asLong()).isEqualTo(850_000 - electricityPart);

    // No family can be over-collected, and a charge with a receipt cannot be voided or replaced.
    ResponseEntity<JsonNode> over = f().post("/api/v1/payment-receipts", Map.of(
        "totalAmount", MOTORCYCLE, "paymentMethod", "CASH", "payerName", "Chủ hộ",
        "allocations", List.of(Map.of("parkingChargeId", motorcycleCharge, "amount", MOTORCYCLE))));
    assertThat(over.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(over)).isEqualTo("ALLOCATION_EXCEEDS_OUTSTANDING");
    assertThat(f().post("/api/v1/parking-charges/" + motorcycleCharge + "/void", Map.of("reason", "Sai"))
        .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    ResponseEntity<JsonNode> blockedReplace = f().post("/api/v1/utility-notices/"
        + electricityNotice.getBody().get("id").asText() + "/replace", withReason(notice("ELECTRICITY", "EVN", 900_000)));
    assertThat(blockedReplace.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(V2Fixture.code(blockedReplace)).isEqualTo("UTILITY_NOTICE_STATE_CONFLICT");

    // Statistics see the net collection of each family.
    JsonNode parkingStats = f().get("/api/v1/statistics/parking-fees?monthFrom=" + month + "&monthTo=" + month)
        .getBody();
    assertThat(parkingStats.get("totals").get("netCollected").asLong()).isGreaterThanOrEqualTo(MOTORCYCLE);
    JsonNode utilityStats = f().get("/api/v1/statistics/utility-charges?monthFrom=" + month + "&monthTo=" + month
        + "&utilityType=ELECTRICITY").getBody();
    assertThat(utilityStats.get("totals").get("netCollected").asLong()).isGreaterThanOrEqualTo(electricityPart);

    // Reversing the one receipt restores the balance of every family at once.
    assertThat(f().post("/api/v1/payment-receipts/" + receiptId + "/reverse", Map.of("reason", "Nhập sai"))
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(mandatory(mandatoryId).get("outstandingAmount").asLong()).isEqualTo(mandatoryDue);
    assertThat(parkingById(motorcycleCharge).get("outstandingAmount").asLong()).isEqualTo(MOTORCYCLE);
    assertThat(utility(electricity).get("outstandingAmount").asLong()).isEqualTo(850_000);

    // Parking: void, then atomically replace; repeating the replacement is idempotent.
    assertThat(f().post("/api/v1/parking-charges/" + motorcycleCharge + "/void", Map.of("reason", "Đăng ký sai"))
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(parkingById(motorcycleCharge).get("lifecycleStatus").asText()).isEqualTo("VOID");
    ResponseEntity<JsonNode> replaced = f().post("/api/v1/parking-charges/" + motorcycleCharge + "/replace",
        Map.of("reason", "Tạo lại"));
    assertThat(replaced.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(replaced.getBody().get("replacesChargeId").asText()).isEqualTo(motorcycleCharge);
    assertThat(replaced.getBody().get("amountDue").asLong()).isEqualTo(MOTORCYCLE);
    assertThat(replaced.getBody().get("dueDate").asText()).isEqualTo(dueDate.toString());
    ResponseEntity<JsonNode> again = f().post("/api/v1/parking-charges/" + motorcycleCharge + "/replace",
        Map.of("reason", "Tạo lại"));
    assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(again.getBody().get("id").asText()).isEqualTo(replaced.getBody().get("id").asText());
    assertThat(f().get("/api/v1/parking-charges?billingMonth=" + month + "&apartmentId=" + apartment
        + "&status=ACTIVE").getBody().get("items")).hasSize(2);

    // Utility: with the receipt reversed the active notice is replaced with the corrected amount.
    ResponseEntity<JsonNode> corrected = f().post("/api/v1/utility-notices/"
        + electricityNotice.getBody().get("id").asText() + "/replace", withReason(notice("ELECTRICITY", "EVN", 900_000)));
    assertThat(corrected.getStatusCode()).as(corrected.toString()).isEqualTo(HttpStatus.CREATED);
    assertThat(corrected.getBody().get("amount").asLong()).isEqualTo(900_000);
    assertThat(utility(electricity).get("lifecycleStatus").asText()).isEqualTo("VOID");
    assertThat(utility(corrected.getBody().get("utilityChargeId").asText()).get("amountDue").asLong())
        .isEqualTo(900_000);
  }

  private static Map<String, Object> withReason(Map<String, Object> body) {
    Map<String, Object> request = new HashMap<>(body);
    request.put("reason", "Nhà cung cấp điều chỉnh số tiền");
    return request;
  }
}
