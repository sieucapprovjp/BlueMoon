package vn.bluemoon.fee.collection;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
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
import vn.bluemoon.fee.collection.ChargeFamily;
import vn.bluemoon.fee.collection.controller.PaymentReceiptController;
import vn.bluemoon.fee.collection.dto.PaymentAllocationResponse;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.collection.dto.PaymentReceiptListResponse;
import vn.bluemoon.fee.collection.dto.PaymentReceiptResponse;
import vn.bluemoon.fee.collection.service.PaymentReceiptService;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeExceptionHandler;
import vn.bluemoon.fee.rate.FeeCode;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = PaymentReceiptController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, FeeExceptionHandler.class})
class PaymentReceiptWebTest {
  private static final UUID CHARGE = UUID.randomUUID();

  @Autowired MockMvc mvc;
  @MockitoBean PaymentReceiptService service;

  private PaymentReceiptResponse receipt() {
    return new PaymentReceiptResponse(UUID.randomUUID(), "PAY-0000000001", 125501,
        Instant.parse("2027-01-05T03:00:00Z"), PaymentMethod.CASH, null, "Nguyễn Văn An", null,
        UUID.randomUUID(), null, ReceiptStatus.EFFECTIVE,
        List.of(new PaymentAllocationResponse(UUID.randomUUID(), ChargeFamily.MANDATORY,
            LocalDate.of(2027, 1, 1), CHARGE, null, null, UUID.randomUUID(), "A-0101",
            LocalDate.of(2027, 1, 1), FeeCode.SERVICE_FEE, null, null, null, null, 125501)),
        null, Instant.parse("2027-01-05T03:00:01Z"));
  }

  private String body(String totalAmount, String amount) {
    return """
        {"totalAmount":%s,"paymentMethod":"CASH","payerName":"Nguyễn Văn An",
         "allocations":[{"mandatoryChargeId":"%s","amount":%s}]}
        """.formatted(totalAmount, CHARGE, amount);
  }

  @Test
  void createsAReceiptAndReturns201() throws Exception {
    when(service.create(any())).thenReturn(receipt());

    mvc.perform(post("/api/v1/payment-receipts").contentType(MediaType.APPLICATION_JSON)
            .content(body("125501", "125501")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.receiptNumber").value("PAY-0000000001"))
        .andExpect(jsonPath("$.status").value("EFFECTIVE"))
        .andExpect(jsonPath("$.allocations[0].apartmentCode").value("A-0101"))
        .andExpect(jsonPath("$.reversal").doesNotExist());
  }

  @Test
  void acceptsParkingAndUtilityAllocationsAndOmitsAbsentIds() throws Exception {
    UUID parking = UUID.randomUUID();
    PaymentReceiptResponse response = new PaymentReceiptResponse(UUID.randomUUID(), "PAY-0000000002",
        70000, Instant.parse("2027-01-05T03:00:00Z"), PaymentMethod.CASH, null, "Nguyễn Văn An", null,
        UUID.randomUUID(), null, ReceiptStatus.EFFECTIVE,
        List.of(new PaymentAllocationResponse(UUID.randomUUID(), ChargeFamily.PARKING,
            LocalDate.of(2027, 1, 1), null, parking, null, UUID.randomUUID(), "A-0101",
            LocalDate.of(2027, 1, 1), null, ParkingFeeCode.MOTORCYCLE_PARKING, UUID.randomUUID(), null,
            null, 70000)),
        null, Instant.parse("2027-01-05T03:00:01Z"));
    when(service.create(any())).thenReturn(response);

    mvc.perform(post("/api/v1/payment-receipts").contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"totalAmount":70000,"paymentMethod":"CASH","payerName":"Nguyễn Văn An",
                 "allocations":[{"parkingChargeId":"%s","amount":70000}]}
                """.formatted(parking)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.allocations[0].chargeFamily").value("PARKING"))
        .andExpect(jsonPath("$.allocations[0].vehicleFeeCode").value("MOTORCYCLE_PARKING"))
        .andExpect(jsonPath("$.allocations[0].parkingChargeId").value(parking.toString()))
        .andExpect(jsonPath("$.allocations[0].mandatoryChargeId").doesNotExist())
        .andExpect(jsonPath("$.allocations[0].feeCode").doesNotExist());
  }

  @Test
  void rejectsMalformedBodiesBeforeTheService() throws Exception {
    for (String content : List.of(
        body("0", "125501"),
        body("125501", "0"),
        body("125501.5", "125501"),
        body("\"125501\"", "125501"),
        "{\"totalAmount\":1,\"paymentMethod\":\"CARD\",\"payerName\":\"x\",\"allocations\":[]}",
        "{\"totalAmount\":1,\"paymentMethod\":\"CASH\",\"payerName\":\"x\",\"allocations\":[]}",
        "{\"totalAmount\":1,\"paymentMethod\":\"CASH\",\"allocations\":[{\"mandatoryChargeId\":\""
            + CHARGE + "\",\"amount\":1}]}",
        body("125501", "125501").replace("\"payerName\"", "\"collectedBy\":\"x\",\"payerName\""))) {
      mvc.perform(post("/api/v1/payment-receipts").contentType(MediaType.APPLICATION_JSON)
              .content(content))
          .andExpect(result -> {
            int status = result.getResponse().getStatus();
            if (status != 400 && status != 422) {
              throw new AssertionError("Expected 400 or 422 but got " + status + " for " + content);
            }
          });
    }
    verifyNoInteractions(service);
  }

  @Test
  void mapsDomainErrors() throws Exception {
    doThrow(FeeException.conflict("ALLOCATION_EXCEEDS_OUTSTANDING", "Too much."))
        .when(service).create(any());
    mvc.perform(post("/api/v1/payment-receipts").contentType(MediaType.APPLICATION_JSON)
            .content(body("125501", "125501")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("ALLOCATION_EXCEEDS_OUTSTANDING"));

    doThrow(FeeException.unprocessable("ALLOCATION_TOTAL_MISMATCH", "totalAmount", "Mismatch."))
        .when(service).create(any());
    mvc.perform(post("/api/v1/payment-receipts").contentType(MediaType.APPLICATION_JSON)
            .content(body("125501", "125501")))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("ALLOCATION_TOTAL_MISMATCH"))
        .andExpect(jsonPath("$.error.details[0].field").value("totalAmount"));
  }

  @Test
  void listsWithFiltersAndSort() throws Exception {
    when(service.list(eq("PAY-0001"), eq("CASH"), eq("EFFECTIVE"), eq(LocalDate.of(2027, 1, 1)),
        eq(LocalDate.of(2027, 1, 31)), any()))
        .thenReturn(new PaymentReceiptListResponse(List.of(), 0, 5, 0, 0));

    mvc.perform(get("/api/v1/payment-receipts").param("receiptNumber", "PAY-0001")
            .param("paymentMethod", "CASH").param("status", "EFFECTIVE")
            .param("paidFrom", "2027-01-01").param("paidTo", "2027-01-31")
            .param("sort", "totalAmount,desc").param("size", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.size").value(5));

    mvc.perform(get("/api/v1/payment-receipts").param("paidFrom", "01/01/2027"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void getsAndReversesAReceipt() throws Exception {
    PaymentReceiptResponse receipt = receipt();
    when(service.get(receipt.id())).thenReturn(receipt);
    when(service.reverse(eq(receipt.id()), any())).thenReturn(receipt);

    mvc.perform(get("/api/v1/payment-receipts/" + receipt.id()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalAmount").value(125501));

    mvc.perform(post("/api/v1/payment-receipts/" + receipt.id() + "/reverse")
            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Wrong amount\"}"))
        .andExpect(status().isOk());
    verify(service).reverse(eq(receipt.id()), any());

    mvc.perform(post("/api/v1/payment-receipts/" + receipt.id() + "/reverse")
            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"  \"}"))
        .andExpect(status().isUnprocessableEntity());

    doThrow(FeeException.conflict("RECEIPT_ALREADY_REVERSED", "Already."))
        .when(service).reverse(eq(receipt.id()), any());
    mvc.perform(post("/api/v1/payment-receipts/" + receipt.id() + "/reverse")
            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Again\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("RECEIPT_ALREADY_REVERSED"));

    doThrow(FeeException.notFound("Missing.")).when(service).get(any());
    mvc.perform(get("/api/v1/payment-receipts/" + UUID.randomUUID()))
        .andExpect(status().isNotFound());
  }
}
