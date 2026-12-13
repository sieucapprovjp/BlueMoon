package vn.bluemoon.fee.collection;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.CollectionFixture;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** Real HTTP and PostgreSQL 18: contribution receipts against campaign and occupancy windows. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class ContributionReceiptIT {
  private static final LocalDate TODAY = LocalDate.now(CollectionFixture.BUILDING_ZONE);

  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private CollectionFixture fixture;

  private CollectionFixture fixture() {
    if (fixture == null) fixture = new CollectionFixture(jdbc, http);
    return fixture;
  }

  @AfterEach
  void cleanUp() {
    if (fixture != null) fixture.cleanUp();
  }

  @Test
  void recordsAContributionAgainstTheOccupyingHouseholdAndFiltersIt() {
    UUID campaign = fixture().campaign("IT Quỹ khuyến học", TODAY.minusDays(10), TODAY.plusDays(10), true);
    UUID household = fixture().household(TODAY.minusDays(30));

    ResponseEntity<JsonNode> created = create(campaign, household, 200000, null, "Trần Thị Bình");
    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    JsonNode receipt = created.getBody();
    assertThat(receipt.get("receiptNumber").asText()).matches("CON-[0-9]{10}");
    assertThat(receipt.get("campaignName").asText()).isEqualTo("IT Quỹ khuyến học");
    assertThat(receipt.get("householdId").asText()).isEqualTo(household.toString());
    assertThat(receipt.get("apartmentCode").asText()).startsWith("E3");
    assertThat(receipt.get("householdOccupancyId").asText()).isNotBlank();
    assertThat(receipt.get("status").asText()).isEqualTo("EFFECTIVE");
    assertThat(receipt.get("collectedBy").asText()).isNotBlank();

    String id = receipt.get("id").asText();
    assertThat(get("/api/v1/contribution-receipts/" + id).getBody().get("amount").asLong())
        .isEqualTo(200000);
    JsonNode byCampaign = get("/api/v1/contribution-receipts?campaignId=" + campaign
        + "&householdId=" + household + "&status=EFFECTIVE&paymentMethod=CASH").getBody();
    assertThat(byCampaign.get("totalElements").asLong()).isEqualTo(1);
    assertThat(get("/api/v1/contribution-receipts?campaignId=" + campaign
        + "&paymentMethod=BANK_TRANSFER").getBody().get("totalElements").asLong()).isZero();
    assertThat(get("/api/v1/contribution-receipts?receiptNumber="
        + receipt.get("receiptNumber").asText().toLowerCase()).getBody().get("totalElements")
        .asLong()).isEqualTo(1);
    assertThat(get("/api/v1/contribution-receipts?paidFrom=" + TODAY.plusDays(1)).getBody()
        .get("items")).isNotNull();
    assertThat(get("/api/v1/contribution-receipts?paidFrom=" + TODAY.plusDays(1)
        + "&paidTo=" + TODAY).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(get("/api/v1/contribution-receipts/" + UUID.randomUUID()).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void enforcesCampaignStateCampaignDatesAndOccupancyWindows() {
    UUID active = fixture().campaign("IT Active", TODAY.minusDays(5), TODAY.plusDays(5), true);
    UUID draft = fixture().campaign("IT Draft", TODAY.minusDays(5), TODAY.plusDays(5), false);
    UUID closed = fixture().campaign("IT Closed", TODAY.minusDays(5), TODAY.plusDays(5), true);
    assertThat(http.exchange("/api/v1/contribution-campaigns/" + closed + "/close",
        HttpMethod.POST, new HttpEntity<>(null), JsonNode.class).getStatusCode())
        .isEqualTo(HttpStatus.OK);
    // The household moves in three days ago, i.e. after the campaign opened.
    UUID household = fixture().household(TODAY.minusDays(3));

    for (UUID campaign : List.of(draft, closed)) {
      ResponseEntity<JsonNode> inactive = create(campaign, household, 1000, null, "Inactive");
      assertThat(inactive.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
      assertThat(code(inactive)).isEqualTo("CAMPAIGN_NOT_ACTIVE");
    }

    // Before the campaign opened.
    ResponseEntity<JsonNode> beforeCampaign =
        create(active, household, 1000, TODAY.minusDays(6), "Too early");
    assertThat(beforeCampaign.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(code(beforeCampaign)).isEqualTo("CONTRIBUTION_OUTSIDE_CAMPAIGN_PERIOD");

    // Inside the campaign but before the household occupied an apartment.
    ResponseEntity<JsonNode> beforeOccupancy =
        create(active, household, 1000, TODAY.minusDays(4), "Not yet living here");
    assertThat(beforeOccupancy.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(code(beforeOccupancy)).isEqualTo("CONTRIBUTION_OUTSIDE_OCCUPANCY");

    // On the first occupied day it is accepted.
    assertThat(create(active, household, 1000, TODAY.minusDays(3), "First day").getStatusCode())
        .isEqualTo(HttpStatus.CREATED);

    assertThat(create(UUID.randomUUID(), household, 1000, null, "No campaign").getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(create(active, UUID.randomUUID(), 1000, null, "No household").getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(create(active, household, 0, null, "Zero").getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM contribution_receipt WHERE payer_name IN "
        + "('Inactive','Too early','Not yet living here','No campaign','No household','Zero')",
        Long.class)).isZero();
  }

  @Test
  void aReversalIsAllowedOnceAndFreesTheCampaignForCancellation() {
    UUID campaign = fixture().campaign("IT Cancel", TODAY.minusDays(1), TODAY.plusDays(5), true);
    UUID household = fixture().household(TODAY.minusDays(30));
    String id = create(campaign, household, 50000, null, "Reversible").getBody().get("id").asText();

    ResponseEntity<JsonNode> blocked = post("/api/v1/contribution-campaigns/" + campaign + "/cancel",
        null);
    assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(code(blocked)).isEqualTo("CAMPAIGN_HAS_CONTRIBUTIONS");

    assertThat(post("/api/v1/contribution-receipts/" + id + "/reverse", Map.of("reason", " "))
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<JsonNode> reversed = post("/api/v1/contribution-receipts/" + id + "/reverse",
        Map.of("reason", "Paid twice by mistake"));
    assertThat(reversed.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(reversed.getBody().get("status").asText()).isEqualTo("REVERSED");
    assertThat(reversed.getBody().get("reversal").get("reason").asText())
        .isEqualTo("Paid twice by mistake");
    assertThat(reversed.getBody().get("amount").asLong()).isEqualTo(50000);

    ResponseEntity<JsonNode> again = post("/api/v1/contribution-receipts/" + id + "/reverse",
        Map.of("reason", "Again"));
    assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(code(again)).isEqualTo("RECEIPT_ALREADY_REVERSED");
    assertThat(post("/api/v1/contribution-receipts/" + UUID.randomUUID() + "/reverse",
        Map.of("reason", "x")).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

    assertThat(post("/api/v1/contribution-campaigns/" + campaign + "/cancel", null).getStatusCode())
        .isEqualTo(HttpStatus.OK);
  }

  private ResponseEntity<JsonNode> create(UUID campaign, UUID household, long amount,
      LocalDate paidOn, String payer) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("campaignId", campaign.toString());
    body.put("householdId", household.toString());
    body.put("amount", amount);
    body.put("paymentMethod", "CASH");
    body.put("payerName", payer);
    // Noon in the building's zone keeps the business date unambiguous.
    if (paidOn != null) {
      body.put("paidAt", paidOn.atTime(12, 0).atZone(CollectionFixture.BUILDING_ZONE)
          .toInstant().toString());
    }
    return post("/api/v1/contribution-receipts", body);
  }

  private ResponseEntity<JsonNode> post(String path, Object body) {
    return http.exchange(path, HttpMethod.POST, new HttpEntity<>(body), JsonNode.class);
  }

  private ResponseEntity<JsonNode> get(String path) {
    return http.getForEntity(path, JsonNode.class);
  }

  private String code(ResponseEntity<JsonNode> response) {
    return response.getBody().get("error").get("code").asText();
  }
}
