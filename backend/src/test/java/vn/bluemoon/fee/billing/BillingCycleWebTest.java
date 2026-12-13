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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import vn.bluemoon.common.exception.ApiError;
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.RequestIdFilter;
import vn.bluemoon.config.SecurityConfig;
import vn.bluemoon.fee.billing.controller.BillingCycleController;
import vn.bluemoon.fee.billing.dto.BillingCycleListResponse;
import vn.bluemoon.fee.billing.dto.BillingCyclePreviewResponse;
import vn.bluemoon.fee.billing.dto.BillingCycleResponse;
import vn.bluemoon.fee.billing.dto.BillingFeeTotal;
import vn.bluemoon.fee.billing.dto.BillingPreviewApartment;
import vn.bluemoon.fee.billing.dto.BillingPreviewChargeLine;
import vn.bluemoon.fee.billing.dto.BillingPreviewWarning;
import vn.bluemoon.fee.billing.dto.BillingRateSnapshot;
import vn.bluemoon.fee.billing.service.BillingCycleService;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeExceptionHandler;
import vn.bluemoon.fee.rate.FeeCode;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = BillingCycleController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, FeeExceptionHandler.class})
class BillingCycleWebTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @MockitoBean BillingCycleService service;

  private Map<String, Object> confirmBody() {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("month", "2027-01-01");
    body.put("dueDate", "2027-01-15");
    return body;
  }

  private BillingCycleResponse cycle() {
    return new BillingCycleResponse(UUID.randomUUID(), LocalDate.of(2027, 1, 1),
        LocalDate.of(2027, 1, 15), Instant.parse("2027-01-05T00:00:00Z"), 2, 476201);
  }

  private BillingCyclePreviewResponse preview() {
    UUID apartmentId = UUID.randomUUID();
    UUID owner = UUID.randomUUID();
    UUID rateId = UUID.randomUUID();
    return new BillingCyclePreviewResponse(LocalDate.of(2027, 1, 1),
        List.of(
            new BillingRateSnapshot(FeeCode.SERVICE_FEE, rateId, 2505, LocalDate.of(2027, 1, 1)),
            new BillingRateSnapshot(FeeCode.MANAGEMENT_FEE, UUID.randomUUID(), 7000,
                LocalDate.of(2027, 1, 1))),
        List.of(
            new BillingFeeTotal(FeeCode.SERVICE_FEE, 1, 125501),
            new BillingFeeTotal(FeeCode.MANAGEMENT_FEE, 1, 350700)),
        List.of(new BillingPreviewApartment(apartmentId, "A-0101", owner,
            new BigDecimal("50.10"),
            List.of(new BillingPreviewChargeLine(FeeCode.SERVICE_FEE, rateId, 2505, 125501)),
            125501)),
        List.of(new BillingPreviewWarning(
            BillingPreviewWarningCode.APARTMENT_WITHOUT_OWNER, UUID.randomUUID(), "A-0102")));
  }

  @Test
  void previewsAMonthWithoutPersistingAnything() throws Exception {
    when(service.preview(LocalDate.of(2027, 1, 1))).thenReturn(preview());

    mvc.perform(get("/api/v1/billing-cycles/preview").param("month", "2027-01-01"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.month").value("2027-01-01"))
        .andExpect(jsonPath("$.rates.length()").value(2))
        .andExpect(jsonPath("$.apartments[0].apartmentCode").value("A-0101"))
        .andExpect(jsonPath("$.apartments[0].charges[0].amountDue").value(125501))
        .andExpect(jsonPath("$.warnings[0].code").value("APARTMENT_WITHOUT_OWNER"));

    verify(service).preview(LocalDate.of(2027, 1, 1));
  }

  @Test
  void returns201OnCreationAnd200OnARepeatedMonth() throws Exception {
    BillingCycleResponse cycle = cycle();
    when(service.confirm(any())).thenReturn(new BillingCycleService.Confirmation(cycle, true));

    mvc.perform(post("/api/v1/billing-cycles").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(confirmBody())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.billingMonth").value("2027-01-01"))
        .andExpect(jsonPath("$.chargeCount").value(2));

    when(service.confirm(any())).thenReturn(new BillingCycleService.Confirmation(cycle, false));
    mvc.perform(post("/api/v1/billing-cycles").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(confirmBody())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.billingMonth").value("2027-01-01"));
  }

  @Test
  void rejectsMissingAndUnknownFields() throws Exception {
    for (String field : List.of("month", "dueDate")) {
      Map<String, Object> body = confirmBody();
      body.remove(field);
      mvc.perform(post("/api/v1/billing-cycles").contentType(MediaType.APPLICATION_JSON)
              .content(json.writeValueAsBytes(body)))
          .andExpect(status().isUnprocessableEntity())
          .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }
    Map<String, Object> unknown = confirmBody();
    unknown.put("confirmedBy", UUID.randomUUID());
    mvc.perform(post("/api/v1/billing-cycles").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(unknown)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.details[0].field").doesNotExist());
    verifyNoInteractions(service);
  }

  @Test
  void malformedDatesReturn400() throws Exception {
    for (Object date : List.of("2027-01-15T00:00:00Z", "01/2027", "2027-13-01", 20270101)) {
      Map<String, Object> body = confirmBody();
      body.put("dueDate", date);
      mvc.perform(post("/api/v1/billing-cycles").contentType(MediaType.APPLICATION_JSON)
              .content(json.writeValueAsBytes(body)))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
    }
    verifyNoInteractions(service);
  }

  @Test
  void mapsBillingConflictsAndTheirDetails() throws Exception {
    doThrow(FeeException.conflict("APARTMENT_WITHOUT_OWNER", "No owner.",
        List.of(new ApiError.Detail("apartmentCode", "APARTMENT_WITHOUT_OWNER", "A-0102"))))
        .when(service).confirm(any());

    mvc.perform(post("/api/v1/billing-cycles").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(confirmBody())))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("APARTMENT_WITHOUT_OWNER"))
        .andExpect(jsonPath("$.error.details[0].field").value("apartmentCode"))
        .andExpect(jsonPath("$.error.details[0].message").value("A-0102"));

    doThrow(FeeException.notFound("Missing.")).when(service).get(any());
    mvc.perform(get("/api/v1/billing-cycles/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }

  @Test
  void passesCycleFiltersAndPaginationToTheService() throws Exception {
    when(service.list(eq(LocalDate.of(2027, 1, 1)), eq(LocalDate.of(2027, 3, 1)), any()))
        .thenReturn(new BillingCycleListResponse(List.of(), 0, 5, 0, 0));

    mvc.perform(get("/api/v1/billing-cycles")
            .param("monthFrom", "2027-01-01")
            .param("monthTo", "2027-03-01")
            .param("sort", "dueDate,desc")
            .param("page", "0")
            .param("size", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(5));

    verify(service).list(eq(LocalDate.of(2027, 1, 1)), eq(LocalDate.of(2027, 3, 1)), any());
  }

  @Test
  void getsOneCycle() throws Exception {
    BillingCycleResponse cycle = cycle();
    when(service.get(cycle.id())).thenReturn(cycle);

    mvc.perform(get("/api/v1/billing-cycles/" + cycle.id()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(cycle.id().toString()))
        .andExpect(jsonPath("$.dueDate").value("2027-01-15"));
  }
}
