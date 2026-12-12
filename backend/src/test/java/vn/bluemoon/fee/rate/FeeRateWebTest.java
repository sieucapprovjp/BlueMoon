package vn.bluemoon.fee.rate;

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
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.RequestIdFilter;
import vn.bluemoon.config.SecurityConfig;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeExceptionHandler;
import vn.bluemoon.fee.rate.controller.FeeRateController;
import vn.bluemoon.fee.rate.dto.FeeRateListResponse;
import vn.bluemoon.fee.rate.dto.FeeRateResponse;
import vn.bluemoon.fee.rate.service.FeeRateService;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = FeeRateController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, FeeExceptionHandler.class})
class FeeRateWebTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @MockitoBean FeeRateService service;

  private Map<String, Object> valid() {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("feeCode", "SERVICE_FEE");
    body.put("rateVndPerSquareMeter", 8500);
    body.put("effectiveFrom", "2027-01-01");
    return body;
  }

  private FeeRateResponse response(UUID id, LocalDate effectiveTo) {
    return new FeeRateResponse(id, FeeCode.SERVICE_FEE, 8500, LocalDate.of(2027, 1, 1),
        effectiveTo, Instant.parse("2026-12-12T00:00:00Z"), Instant.parse("2026-12-12T00:00:00Z"));
  }

  @Test
  void createsARateAndReturns201() throws Exception {
    UUID id = UUID.randomUUID();
    when(service.create(any())).thenReturn(response(id, null));

    mvc.perform(post("/api/v1/fee-rates").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(valid())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(id.toString()))
        .andExpect(jsonPath("$.feeCode").value("SERVICE_FEE"))
        .andExpect(jsonPath("$.effectiveFrom").value("2027-01-01"))
        .andExpect(jsonPath("$.effectiveTo").doesNotExist());

    verify(service).create(any());
  }

  @Test
  void rejectsMissingRequiredFieldsAndUnknownFields() throws Exception {
    for (String field : List.of("feeCode", "rateVndPerSquareMeter", "effectiveFrom")) {
      Map<String, Object> body = valid();
      body.remove(field);
      mvc.perform(post("/api/v1/fee-rates").contentType(MediaType.APPLICATION_JSON)
              .content(json.writeValueAsBytes(body)))
          .andExpect(status().isUnprocessableEntity())
          .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }
    for (Object value : List.of(true, 0, -1, "8500")) {
      Map<String, Object> body = valid();
      body.put("unexpected", value);
      body.put("status", "ACTIVE");
      mvc.perform(post("/api/v1/fee-rates").contentType(MediaType.APPLICATION_JSON)
              .content(json.writeValueAsBytes(body)))
          .andExpect(status().isUnprocessableEntity())
          .andExpect(jsonPath("$.error.details[0].field").doesNotExist());
    }
    verifyNoInteractions(service);
  }

  @Test
  void malformedDatesAndTypesReturn400() throws Exception {
    for (Object date : List.of("2026-02-30", "2027-13-01", "01/2027",
        "2027-01-01T00:00:00Z", new int[] {2027, 1, 1})) {
      Map<String, Object> body = valid();
      body.put("effectiveFrom", date);
      mvc.perform(post("/api/v1/fee-rates").contentType(MediaType.APPLICATION_JSON)
              .content(json.writeValueAsBytes(body)))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
    }
    verifyNoInteractions(service);
  }

  @Test
  void mapsDomainFailuresToContractStatuses() throws Exception {
    doThrow(FeeException.validation("rateVndPerSquareMeter", "Out of range."))
        .when(service).create(any());
    mvc.perform(post("/api/v1/fee-rates").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(valid())))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.details[0].field").value("rateVndPerSquareMeter"));

    doThrow(FeeException.conflict("FEE_RATE_OVERLAP", "Overlap."))
        .when(service).create(any());
    mvc.perform(post("/api/v1/fee-rates").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(valid())))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("FEE_RATE_OVERLAP"));

    doThrow(FeeException.notFound("Missing.")).when(service).get(any());
    mvc.perform(get("/api/v1/fee-rates/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }

  @Test
  void passesListFiltersAndPaginationToTheService() throws Exception {
    when(service.list(eq("SERVICE_FEE"), eq(LocalDate.of(2027, 1, 1)), any()))
        .thenReturn(new FeeRateListResponse(List.of(), 0, 5, 0, 0));

    mvc.perform(get("/api/v1/fee-rates")
            .param("feeCode", "SERVICE_FEE")
            .param("effectiveMonth", "2027-01-01")
            .param("sort", "effectiveFrom,desc")
            .param("page", "0")
            .param("size", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(5));

    verify(service).list(eq("SERVICE_FEE"), eq(LocalDate.of(2027, 1, 1)), any());
  }

  @Test
  void closesARate() throws Exception {
    UUID id = UUID.randomUUID();
    when(service.close(eq(id), any())).thenReturn(response(id, LocalDate.of(2027, 7, 1)));

    mvc.perform(post("/api/v1/fee-rates/" + id + "/close")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"effectiveTo\":\"2027-07-01\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.effectiveTo").value("2027-07-01"));
  }
}
