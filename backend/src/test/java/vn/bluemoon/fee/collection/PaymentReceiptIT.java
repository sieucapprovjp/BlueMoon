package vn.bluemoon.fee.collection;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.CollectionFixture;
import vn.bluemoon.testsupport.CollectionFixture.Billing;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** Real HTTP and PostgreSQL 18: receipts, allocations, reversals, and their concurrency guards. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class PaymentReceiptIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  @LocalServerPort int port;
  private CollectionFixture fixture;
  private final int year = 2100 + ThreadLocalRandom.current().nextInt(50);

  private CollectionFixture fixture() {
    if (fixture == null) fixture = new CollectionFixture(jdbc, http);
    return fixture;
  }

  @AfterEach
  void cleanUp() {
    if (fixture != null) fixture.cleanUp();
  }

  private Billing billing(int month) {
    return fixture().billing(LocalDate.of(year, month, 1), new BigDecimal("50.10"));
  }

  @Test
  void recordsPartialAndMultiChargeReceiptsAndDerivesChargeState() {
    Billing billing = billing(3);
    assertThat(billing.serviceAmount()).isEqualTo(125501);
    assertThat(billing.managementAmount()).isEqualTo(350700);

    ResponseEntity<JsonNode> first = createReceipt("CASH", "Nguyễn Văn An", null, null,
        line(billing.serviceChargeId(), 100000), line(billing.managementChargeId(), 50000));
    assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    JsonNode receipt = first.getBody();
    assertThat(receipt.get("receiptNumber").asText()).matches("PAY-[0-9]{10}");
    assertThat(receipt.get("totalAmount").asLong()).isEqualTo(150000);
    assertThat(receipt.get("status").asText()).isEqualTo("EFFECTIVE");
    assertThat(receipt.get("payerName").asText()).isEqualTo("Nguyễn Văn An");
    assertThat(receipt.get("collectedBy").asText()).isNotBlank();
    assertThat(receipt.get("allocations")).hasSize(2);
    assertThat(receipt.get("allocations").get(0).get("apartmentCode").asText()).startsWith("E3");

    JsonNode service = charge(billing.serviceChargeId());
    assertThat(service.get("paidAmount").asLong()).isEqualTo(100000);
    assertThat(service.get("outstandingAmount").asLong()).isEqualTo(25501);
    assertThat(service.get("paymentStatus").asText()).isEqualTo("PARTIALLY_PAID");

    // A second receipt, bank transfer with a reference and a linked payer, settles the service fee.
    ResponseEntity<JsonNode> second = createReceipt("BANK_TRANSFER", "Công ty Hoa Sen",
        "FT27009999", billing.personId(), line(billing.serviceChargeId(), 25501));
    assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(second.getBody().get("paymentReference").asText()).isEqualTo("FT27009999");
    assertThat(second.getBody().get("payerPersonId").asText())
        .isEqualTo(billing.personId().toString());
    assertThat(charge(billing.serviceChargeId()).get("paymentStatus").asText()).isEqualTo("PAID");
    assertThat(second.getBody().get("receiptNumber").asText())
        .isNotEqualTo(receipt.get("receiptNumber").asText());

    String number = receipt.get("receiptNumber").asText();
    JsonNode byNumber = get("/api/v1/payment-receipts?receiptNumber=" + number.toLowerCase()).getBody();
    assertThat(byNumber.get("totalElements").asLong()).isEqualTo(1);
    assertThat(byNumber.get("items").get(0).get("allocations")).hasSize(2);

    JsonNode transfers = get("/api/v1/payment-receipts?paymentMethod=BANK_TRANSFER&status=EFFECTIVE"
        + "&paidFrom=" + LocalDate.now(CollectionFixture.BUILDING_ZONE)
        + "&paidTo=" + LocalDate.now(CollectionFixture.BUILDING_ZONE)
        + "&sort=totalAmount,asc&size=100").getBody();
    assertThat(ids(transfers)).contains(second.getBody().get("id").asText());
    assertThat(ids(transfers)).doesNotContain(receipt.get("id").asText());

    assertThat(get("/api/v1/payment-receipts/" + receipt.get("id").asText()).getBody()
        .get("allocations")).hasSize(2);
    assertThat(get("/api/v1/payment-receipts/" + UUID.randomUUID()).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void rejectsInvalidReceiptsWithoutPartialWrites() {
    Billing billing = billing(4);

    ResponseEntity<JsonNode> overpaid = createReceipt("CASH", "Overpay", null, null,
        line(billing.serviceChargeId(), billing.serviceAmount() + 1));
    assertThat(overpaid.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(code(overpaid)).isEqualTo("ALLOCATION_EXCEEDS_OUTSTANDING");
    assertThat(overpaid.getBody().get("error").get("details").get(0).get("field").asText())
        .isEqualTo("allocations[0].amount");

    // The first line is fine, the second overpays: nothing may be stored.
    ResponseEntity<JsonNode> atomic = createReceipt("CASH", "Atomic", null, null,
        line(billing.serviceChargeId(), 1000),
        line(billing.managementChargeId(), billing.managementAmount() + 1));
    assertThat(atomic.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(receiptsNamed("Atomic")).isZero();
    assertThat(charge(billing.serviceChargeId()).get("paidAmount").asLong()).isZero();

    Map<String, Object> mismatch = body("CASH", "Mismatch", null, null,
        line(billing.serviceChargeId(), 1000));
    mismatch.put("totalAmount", 999);
    ResponseEntity<JsonNode> mismatched = post("/api/v1/payment-receipts", mismatch);
    assertThat(mismatched.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(code(mismatched)).isEqualTo("ALLOCATION_TOTAL_MISMATCH");

    ResponseEntity<JsonNode> duplicate = createReceipt("CASH", "Dup", null, null,
        line(billing.serviceChargeId(), 500), line(billing.serviceChargeId(), 500));
    assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    ResponseEntity<JsonNode> unknown = createReceipt("CASH", "Unknown", null, null,
        line(UUID.randomUUID(), 500));
    assertThat(unknown.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    ResponseEntity<JsonNode> unknownPayer = createReceipt("CASH", "Ghost", null, UUID.randomUUID(),
        line(billing.serviceChargeId(), 500));
    assertThat(unknownPayer.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    Map<String, Object> future = body("CASH", "Future", null, null,
        line(billing.serviceChargeId(), 500));
    future.put("paidAt", Instant.now().plusSeconds(86400).toString());
    assertThat(post("/api/v1/payment-receipts", future).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    Map<String, Object> blankPayer = body("CASH", "   ", null, null,
        line(billing.serviceChargeId(), 500));
    assertThat(post("/api/v1/payment-receipts", blankPayer).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    assertThat(post("/api/v1/mandatory-charges/" + billing.managementChargeId() + "/void",
        Map.of("reason", "Wrong snapshot")).getStatusCode()).isEqualTo(HttpStatus.OK);
    ResponseEntity<JsonNode> voided = createReceipt("CASH", "Voided", null, null,
        line(billing.managementChargeId(), 500));
    assertThat(voided.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(code(voided)).isEqualTo("CHARGE_NOT_PAYABLE");

    assertThat(receiptsNamed("Overpay") + receiptsNamed("Mismatch") + receiptsNamed("Dup")
        + receiptsNamed("Unknown") + receiptsNamed("Ghost") + receiptsNamed("Future")
        + receiptsNamed("Voided")).isZero();
  }

  @Test
  void reversalReopensTheBalanceOnceAndUnblocksVoiding() {
    Billing billing = billing(5);
    JsonNode receipt = createReceipt("CASH", "Reverse Me", null, null,
        line(billing.serviceChargeId(), billing.serviceAmount())).getBody();
    String id = receipt.get("id").asText();
    assertThat(charge(billing.serviceChargeId()).get("paymentStatus").asText()).isEqualTo("PAID");
    assertThat(post("/api/v1/mandatory-charges/" + billing.serviceChargeId() + "/void",
        Map.of("reason", "Too early")).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

    assertThat(post("/api/v1/payment-receipts/" + id + "/reverse", Map.of("reason", "  "))
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(post("/api/v1/payment-receipts/" + UUID.randomUUID() + "/reverse",
        Map.of("reason", "x")).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

    ResponseEntity<JsonNode> reversed = post("/api/v1/payment-receipts/" + id + "/reverse",
        Map.of("reason", "Entered the wrong amount"));
    assertThat(reversed.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(reversed.getBody().get("status").asText()).isEqualTo("REVERSED");
    assertThat(reversed.getBody().get("reversal").get("reason").asText())
        .isEqualTo("Entered the wrong amount");
    assertThat(reversed.getBody().get("reversal").get("reversedBy").asText())
        .isEqualTo(receipt.get("collectedBy").asText());
    // The original receipt and allocations are untouched.
    assertThat(reversed.getBody().get("totalAmount").asLong()).isEqualTo(billing.serviceAmount());
    assertThat(reversed.getBody().get("allocations")).hasSize(1);

    JsonNode reopened = charge(billing.serviceChargeId());
    assertThat(reopened.get("paidAmount").asLong()).isZero();
    assertThat(reopened.get("outstandingAmount").asLong()).isEqualTo(billing.serviceAmount());

    ResponseEntity<JsonNode> again = post("/api/v1/payment-receipts/" + id + "/reverse",
        Map.of("reason", "Again"));
    assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(code(again)).isEqualTo("RECEIPT_ALREADY_REVERSED");

    assertThat(ids(get("/api/v1/payment-receipts?status=REVERSED&size=100").getBody()))
        .contains(id);
    assertThat(ids(get("/api/v1/payment-receipts?status=EFFECTIVE&size=100").getBody()))
        .doesNotContain(id);

    // The same charge can be paid in full again, and voiding stays blocked until that is reversed.
    JsonNode repaid = createReceipt("CASH", "Repay", null, null,
        line(billing.serviceChargeId(), billing.serviceAmount())).getBody();
    assertThat(charge(billing.serviceChargeId()).get("paymentStatus").asText()).isEqualTo("PAID");
    assertThat(post("/api/v1/payment-receipts/" + repaid.get("id").asText() + "/reverse",
        Map.of("reason", "Cheque bounced")).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(post("/api/v1/mandatory-charges/" + billing.serviceChargeId() + "/void",
        Map.of("reason", "Now allowed")).getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  @Test
  void concurrentReceiptsCannotJointlyOverpayAChargeAndOnlyOneReversalWins() throws Exception {
    Billing billing = billing(6);
    long amount = billing.serviceAmount();

    List<ResponseEntity<JsonNode>> results = runConcurrently(
        () -> createReceipt("CASH", "Racer A", null, null, line(billing.serviceChargeId(), amount)),
        () -> createReceipt("CASH", "Racer B", null, null, line(billing.serviceChargeId(), amount)));
    List<HttpStatus> statuses = results.stream()
        .map(result -> HttpStatus.valueOf(result.getStatusCode().value())).sorted().toList();
    assertThat(statuses).containsExactly(HttpStatus.CREATED, HttpStatus.CONFLICT);
    assertThat(jdbc.queryForObject("""
        SELECT COALESCE(sum(amount), 0) FROM payment_allocation WHERE mandatory_charge_id = ?
        """, Long.class, billing.serviceChargeId())).isEqualTo(amount);

    ResponseEntity<JsonNode> winner = results.stream()
        .filter(result -> result.getStatusCode() == HttpStatus.CREATED).findFirst().orElseThrow();
    String id = winner.getBody().get("id").asText();
    List<ResponseEntity<JsonNode>> reversals = runConcurrently(
        () -> post("/api/v1/payment-receipts/" + id + "/reverse", Map.of("reason", "Race one")),
        () -> post("/api/v1/payment-receipts/" + id + "/reverse", Map.of("reason", "Race two")));
    assertThat(reversals.stream().map(result -> result.getStatusCode().value()).sorted().toList())
        .containsExactly(200, 409);
    assertThat(jdbc.queryForObject(
        "SELECT count(*) FROM payment_receipt_reversal WHERE payment_receipt_id = ?::uuid",
        Long.class, id)).isEqualTo(1);
  }

  @Test
  void requiresAuthenticationAndNeverTrustsClientSuppliedCollectors() {
    TestRestTemplate anonymous = new TestRestTemplate();
    String base = "http://localhost:" + port;
    assertThat(anonymous.getForEntity(base + "/api/v1/payment-receipts", JsonNode.class)
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(anonymous.getForEntity(base + "/api/v1/contribution-receipts", JsonNode.class)
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(anonymous.getForEntity(base + "/api/v1/statistics/mandatory-fees", JsonNode.class)
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

    Billing billing = billing(7);
    Map<String, Object> forged = body("CASH", "Forger", null, null,
        line(billing.serviceChargeId(), 1000));
    forged.put("collectedBy", UUID.randomUUID().toString());
    ResponseEntity<JsonNode> rejected = post("/api/v1/payment-receipts", forged);
    assertThat(rejected.getStatusCode().is4xxClientError()).isTrue();
    assertThat(receiptsNamed("Forger")).isZero();
  }

  private <T> List<T> runConcurrently(Callable<T> first, Callable<T> second) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      CountDownLatch ready = new CountDownLatch(2);
      CountDownLatch go = new CountDownLatch(1);
      List<Future<T>> futures = new ArrayList<>();
      for (Callable<T> task : List.of(first, second)) {
        futures.add(pool.submit(() -> {
          ready.countDown();
          go.await();
          return task.call();
        }));
      }
      ready.await();
      go.countDown();
      List<T> results = new ArrayList<>();
      for (Future<T> future : futures) results.add(future.get());
      return results;
    } finally {
      pool.shutdownNow();
    }
  }

  private Map<String, Object> line(UUID charge, long amount) {
    Map<String, Object> line = new LinkedHashMap<>();
    line.put("mandatoryChargeId", charge.toString());
    line.put("amount", amount);
    return line;
  }

  @SafeVarargs
  private Map<String, Object> body(String method, String payer, String reference, UUID payerPerson,
      Map<String, Object>... lines) {
    Map<String, Object> body = new LinkedHashMap<>();
    long total = 0;
    for (Map<String, Object> line : lines) total += (Long) line.get("amount");
    body.put("totalAmount", total);
    body.put("paymentMethod", method);
    body.put("payerName", payer);
    if (reference != null) body.put("paymentReference", reference);
    if (payerPerson != null) body.put("payerPersonId", payerPerson.toString());
    body.put("allocations", List.of(lines));
    return body;
  }

  @SafeVarargs
  private ResponseEntity<JsonNode> createReceipt(String method, String payer, String reference,
      UUID payerPerson, Map<String, Object>... lines) {
    return post("/api/v1/payment-receipts", body(method, payer, reference, payerPerson, lines));
  }

  private ResponseEntity<JsonNode> post(String path, Object body) {
    return http.exchange(path, HttpMethod.POST, new HttpEntity<>(body), JsonNode.class);
  }

  private ResponseEntity<JsonNode> get(String path) {
    return http.getForEntity(path, JsonNode.class);
  }

  private JsonNode charge(UUID id) {
    return get("/api/v1/mandatory-charges/" + id).getBody();
  }

  private String code(ResponseEntity<JsonNode> response) {
    return response.getBody().get("error").get("code").asText();
  }

  private List<String> ids(JsonNode page) {
    List<String> ids = new ArrayList<>();
    for (JsonNode item : page.get("items")) ids.add(item.get("id").asText());
    return ids;
  }

  private long receiptsNamed(String payer) {
    return jdbc.queryForObject("SELECT count(*) FROM payment_receipt WHERE payer_name = ?",
        Long.class, payer);
  }
}
