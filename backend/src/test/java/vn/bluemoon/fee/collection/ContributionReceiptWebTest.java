package vn.bluemoon.fee.collection;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.RequestIdFilter;
import vn.bluemoon.config.SecurityConfig;
import vn.bluemoon.fee.collection.controller.ContributionReceiptController;
import vn.bluemoon.fee.collection.dto.ContributionReceiptListResponse;
import vn.bluemoon.fee.collection.dto.ContributionReceiptResponse;
import vn.bluemoon.fee.collection.service.ContributionReceiptService;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeExceptionHandler;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = ContributionReceiptController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, FeeExceptionHandler.class})
class ContributionReceiptWebTest {
  private static final UUID CAMPAIGN = UUID.randomUUID();
  private static final UUID HOUSEHOLD = UUID.randomUUID();

  @Autowired MockMvc mvc;
  @MockitoBean ContributionReceiptService service;

  private ContributionReceiptResponse receipt() {
    return new ContributionReceiptResponse(UUID.randomUUID(), "CON-0000000001", CAMPAIGN,
        "Quỹ khuyến học", HOUSEHOLD, UUID.randomUUID(), UUID.randomUUID(), "A-0101", 200000,
        Instant.parse("2027-01-05T03:00:00Z"), PaymentMethod.CASH, null, "Trần Thị Bình", null,
        UUID.randomUUID(), null, ReceiptStatus.EFFECTIVE, null,
        Instant.parse("2027-01-05T03:00:01Z"));
  }

  private String body(String amount) {
    return """
        {"campaignId":"%s","householdId":"%s","amount":%s,"paymentMethod":"CASH",
         "payerName":"Trần Thị Bình"}
        """.formatted(CAMPAIGN, HOUSEHOLD, amount);
  }

  @Test
  void createsAContributionReceipt() throws Exception {
    when(service.create(any())).thenReturn(receipt());

    mvc.perform(post("/api/v1/contribution-receipts").contentType(MediaType.APPLICATION_JSON)
            .content(body("200000")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.receiptNumber").value("CON-0000000001"))
        .andExpect(jsonPath("$.apartmentCode").value("A-0101"));
  }

  @Test
  void rejectsInvalidBodiesAndMapsDomainErrors() throws Exception {
    for (String amount : List.of("0", "-5", "10.5", "\"200\"")) {
      mvc.perform(post("/api/v1/contribution-receipts").contentType(MediaType.APPLICATION_JSON)
              .content(body(amount)))
          .andExpect(result -> {
            int status = result.getResponse().getStatus();
            if (status != 400 && status != 422) throw new AssertionError("got " + status);
          });
    }
    verifyNoInteractions(service);

    doThrow(FeeException.conflict("CAMPAIGN_NOT_ACTIVE", "campaignId", "Not active."))
        .when(service).create(any());
    mvc.perform(post("/api/v1/contribution-receipts").contentType(MediaType.APPLICATION_JSON)
            .content(body("200000")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("CAMPAIGN_NOT_ACTIVE"))
        .andExpect(jsonPath("$.error.details[0].field").value("campaignId"));

    doThrow(FeeException.unprocessable("CONTRIBUTION_OUTSIDE_OCCUPANCY", "householdId", "No."))
        .when(service).create(any());
    mvc.perform(post("/api/v1/contribution-receipts").contentType(MediaType.APPLICATION_JSON)
            .content(body("200000")))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("CONTRIBUTION_OUTSIDE_OCCUPANCY"));
  }

  @Test
  void listsGetsAndReverses() throws Exception {
    when(service.list(eq(null), eq(CAMPAIGN), eq(HOUSEHOLD), eq(null), eq("REVERSED"), eq(null),
        eq(null), any())).thenReturn(new ContributionReceiptListResponse(List.of(), 0, 20, 0, 0));
    mvc.perform(get("/api/v1/contribution-receipts").param("campaignId", CAMPAIGN.toString())
            .param("householdId", HOUSEHOLD.toString()).param("status", "REVERSED"))
        .andExpect(status().isOk());

    mvc.perform(get("/api/v1/contribution-receipts").param("campaignId", "not-a-uuid"))
        .andExpect(status().isBadRequest());

    ContributionReceiptResponse receipt = receipt();
    when(service.get(receipt.id())).thenReturn(receipt);
    when(service.reverse(eq(receipt.id()), any())).thenReturn(receipt);
    mvc.perform(get("/api/v1/contribution-receipts/" + receipt.id()))
        .andExpect(status().isOk());
    mvc.perform(post("/api/v1/contribution-receipts/" + receipt.id() + "/reverse")
            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Duplicate\"}"))
        .andExpect(status().isOk());
    mvc.perform(post("/api/v1/contribution-receipts/" + receipt.id() + "/reverse")
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnprocessableEntity());
  }
}
