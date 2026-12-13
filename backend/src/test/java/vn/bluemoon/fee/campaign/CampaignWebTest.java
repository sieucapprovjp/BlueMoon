package vn.bluemoon.fee.campaign;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import vn.bluemoon.fee.campaign.controller.CampaignController;
import vn.bluemoon.fee.campaign.dto.CampaignListResponse;
import vn.bluemoon.fee.campaign.dto.CampaignResponse;
import vn.bluemoon.fee.campaign.service.CampaignService;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeExceptionHandler;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = CampaignController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, FeeExceptionHandler.class})
class CampaignWebTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @MockitoBean CampaignService service;

  private Map<String, Object> valid() {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", "Quỹ vì người nghèo");
    body.put("description", "Ủng hộ");
    body.put("startDate", "2027-01-01");
    body.put("endDate", "2027-03-31");
    body.put("targetAmount", 50000000);
    body.put("suggestedAmount", 100000);
    return body;
  }

  private CampaignResponse response(UUID id, CampaignStatus status) {
    return new CampaignResponse(id, "Quỹ vì người nghèo", "Ủng hộ",
        LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 31), 50000000L, 100000L, status,
        Instant.parse("2026-12-12T00:00:00Z"), Instant.parse("2026-12-12T00:00:00Z"));
  }

  @Test
  void createsADraftCampaign() throws Exception {
    UUID id = UUID.randomUUID();
    when(service.create(any())).thenReturn(response(id, CampaignStatus.DRAFT));

    mvc.perform(post("/api/v1/contribution-campaigns").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(valid())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(id.toString()))
        .andExpect(jsonPath("$.status").value("DRAFT"))
        .andExpect(jsonPath("$.targetAmount").value(50000000));

    verify(service).create(any());
  }

  @Test
  void rejectsMissingFieldsBlankNamesAndUnknownFields() throws Exception {
    for (String field : List.of("name", "startDate", "endDate")) {
      Map<String, Object> body = valid();
      body.remove(field);
      mvc.perform(post("/api/v1/contribution-campaigns").contentType(MediaType.APPLICATION_JSON)
              .content(json.writeValueAsBytes(body)))
          .andExpect(status().isUnprocessableEntity())
          .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }
    for (String name : List.of("", "   ")) {
      Map<String, Object> body = valid();
      body.put("name", name);
      mvc.perform(post("/api/v1/contribution-campaigns").contentType(MediaType.APPLICATION_JSON)
              .content(json.writeValueAsBytes(body)))
          .andExpect(status().isUnprocessableEntity());
    }
    Map<String, Object> unknown = valid();
    unknown.put("status", "ACTIVE");
    mvc.perform(post("/api/v1/contribution-campaigns").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(unknown)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.details[0].field").doesNotExist());
    verifyNoInteractions(service);
  }

  @Test
  void malformedDatesAndAmountsReturn400() throws Exception {
    for (Object date : List.of("2027-02-30", "01/01/2027", "2027-01-01T00:00:00Z", new int[] {2027, 1, 1})) {
      Map<String, Object> body = valid();
      body.put("startDate", date);
      mvc.perform(post("/api/v1/contribution-campaigns").contentType(MediaType.APPLICATION_JSON)
              .content(json.writeValueAsBytes(body)))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
    }
    Map<String, Object> badAmount = valid();
    badAmount.put("targetAmount", "lots");
    mvc.perform(post("/api/v1/contribution-campaigns").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(badAmount)))
        .andExpect(status().isBadRequest());
    verifyNoInteractions(service);
  }

  @Test
  void mapsLifecycleConflictsTo409() throws Exception {
    UUID id = UUID.randomUUID();
    when(service.cancel(id)).thenThrow(FeeException.conflict("CAMPAIGN_HAS_CONTRIBUTIONS", "Has receipts."));

    mvc.perform(post("/api/v1/contribution-campaigns/" + id + "/cancel"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("CAMPAIGN_HAS_CONTRIBUTIONS"));

    when(service.activate(id)).thenThrow(FeeException.conflict("CAMPAIGN_STATE_CONFLICT", "Not draft."));
    mvc.perform(post("/api/v1/contribution-campaigns/" + id + "/activate"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("CAMPAIGN_STATE_CONFLICT"));
  }

  @Test
  void updatesActivatesClosesAndLists() throws Exception {
    UUID id = UUID.randomUUID();
    when(service.update(eq(id), any())).thenReturn(response(id, CampaignStatus.DRAFT));
    mvc.perform(put("/api/v1/contribution-campaigns/" + id)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(valid())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("DRAFT"));

    when(service.activate(id)).thenReturn(response(id, CampaignStatus.ACTIVE));
    mvc.perform(post("/api/v1/contribution-campaigns/" + id + "/activate"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ACTIVE"));

    when(service.close(id)).thenReturn(response(id, CampaignStatus.CLOSED));
    mvc.perform(post("/api/v1/contribution-campaigns/" + id + "/close"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CLOSED"));

    when(service.list(eq("quỹ"), eq("ACTIVE"), eq(LocalDate.of(2027, 1, 1)),
        eq(LocalDate.of(2027, 4, 1)), any()))
        .thenReturn(new CampaignListResponse(List.of(), 0, 20, 0, 0));
    mvc.perform(get("/api/v1/contribution-campaigns")
            .param("q", "quỹ")
            .param("status", "ACTIVE")
            .param("dateFrom", "2027-01-01")
            .param("dateTo", "2027-04-01"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray())
        .andExpect(jsonPath("$.totalElements").value(0));
  }
}
