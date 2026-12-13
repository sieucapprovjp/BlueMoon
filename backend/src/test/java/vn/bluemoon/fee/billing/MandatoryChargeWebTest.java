package vn.bluemoon.fee.billing;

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

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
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
import vn.bluemoon.fee.billing.controller.MandatoryChargeController;
import vn.bluemoon.fee.billing.dto.MandatoryChargeListResponse;
import vn.bluemoon.fee.billing.dto.MandatoryChargeResponse;
import vn.bluemoon.fee.billing.service.MandatoryChargeService;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeExceptionHandler;
import vn.bluemoon.fee.rate.FeeCode;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = MandatoryChargeController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, FeeExceptionHandler.class})
class MandatoryChargeWebTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @MockitoBean MandatoryChargeService service;

  private MandatoryChargeResponse charge(MandatoryChargeLifecycleStatus status) {
    return new MandatoryChargeResponse(UUID.randomUUID(), UUID.randomUUID(),
        LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 15), UUID.randomUUID(), "A-0101",
        UUID.randomUUID(), UUID.randomUUID(), FeeCode.SERVICE_FEE, new BigDecimal("50.10"),
        2505, 125501, status, MandatoryChargePaymentStatus.UNPAID, 0, 125501, null, null, null,
        Instant.parse("2027-01-05T00:00:00Z"));
  }

  @Test
  void listsChargesWithFilters() throws Exception {
    when(service.list(eq(LocalDate.of(2027, 1, 1)), eq("SERVICE_FEE"), eq("ACTIVE"),
        eq("UNPAID"), any())).thenReturn(new MandatoryChargeListResponse(List.of(), 0, 5, 0, 0));

    mvc.perform(get("/api/v1/mandatory-charges")
            .param("billingMonth", "2027-01-01")
            .param("feeCode", "SERVICE_FEE")
            .param("status", "ACTIVE")
            .param("paymentStatus", "UNPAID")
            .param("sort", "amountDue,desc")
            .param("size", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray())
        .andExpect(jsonPath("$.size").value(5));

    verify(service).list(eq(LocalDate.of(2027, 1, 1)), eq("SERVICE_FEE"), eq("ACTIVE"),
        eq("UNPAID"), any());
  }

  @Test
  void voidsAChargeAndRejectsABlankReason() throws Exception {
    UUID id = UUID.randomUUID();
    when(service.voidCharge(eq(id), any()))
        .thenReturn(charge(MandatoryChargeLifecycleStatus.VOID));

    mvc.perform(post("/api/v1/mandatory-charges/" + id + "/void")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"reason\":\"Wrong owner snapshot\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lifecycleStatus").value("VOID"));

    mvc.perform(post("/api/v1/mandatory-charges/" + id + "/void")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"reason\":\"   \"}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

    verify(service).voidCharge(eq(id), any());
  }

  @Test
  void createsAReplacementAndMapsConflicts() throws Exception {
    UUID id = UUID.randomUUID();
    when(service.createReplacement(id))
        .thenReturn(charge(MandatoryChargeLifecycleStatus.ACTIVE));

    mvc.perform(post("/api/v1/mandatory-charges/" + id + "/replacement"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.lifecycleStatus").value("ACTIVE"));

    doThrow(FeeException.conflict("CHARGE_ALREADY_REPLACED", "Already replaced."))
        .when(service).createReplacement(id);
    mvc.perform(post("/api/v1/mandatory-charges/" + id + "/replacement"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("CHARGE_ALREADY_REPLACED"));
  }

  @Test
  void rejectsUnknownVoidFieldsWithoutTouchingTheService() throws Exception {
    UUID id = UUID.randomUUID();
    mvc.perform(post("/api/v1/mandatory-charges/" + id + "/void")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"reason\":\"x\",\"voidedBy\":\"someone\"}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.details[0].field").doesNotExist());
    verifyNoInteractions(service);
  }

  @Test
  void getsOneChargeAndMapsNotFound() throws Exception {
    MandatoryChargeResponse charge = charge(MandatoryChargeLifecycleStatus.ACTIVE);
    when(service.get(charge.id())).thenReturn(charge);

    mvc.perform(get("/api/v1/mandatory-charges/" + charge.id()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
        .andExpect(jsonPath("$.amountDue").value(125501));

    doThrow(FeeException.notFound("Missing.")).when(service).get(any());
    mvc.perform(get("/api/v1/mandatory-charges/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }
}
