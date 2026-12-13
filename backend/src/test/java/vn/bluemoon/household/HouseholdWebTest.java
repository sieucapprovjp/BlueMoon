package vn.bluemoon.household;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.when;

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
import vn.bluemoon.household.controller.HouseholdController;
import vn.bluemoon.household.controller.HouseholdExceptionHandler;
import vn.bluemoon.household.service.HouseholdException;
import vn.bluemoon.household.service.HouseholdService;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = HouseholdController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, HouseholdExceptionHandler.class})
class HouseholdWebTest {
  @Autowired MockMvc mvc;
  @MockitoBean HouseholdService service;

  private static final String ID = "019ac400-0000-7000-8000-000000000001";

  @Test
  void createRejectsMissingFieldsAndUnknownProperties() throws Exception {
    mvc.perform(post("/api/v1/households").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    mvc.perform(post("/api/v1/households").contentType(MediaType.APPLICATION_JSON)
        .content("{\"headPersonId\":\"" + ID + "\",\"startDate\":\"2026-11-01\",\"role\":\"x\"}"))
        .andExpect(status().isUnprocessableEntity());
    verifyNoInteractions(service);
  }

  @Test
  void malformedDatesAndJsonReturn400() throws Exception {
    mvc.perform(post("/api/v1/households").contentType(MediaType.APPLICATION_JSON)
        .content("{\"headPersonId\":\"" + ID + "\",\"startDate\":\"01/11/2026\"}")).andExpect(status().isBadRequest());
    mvc.perform(post("/api/v1/households").contentType(MediaType.APPLICATION_JSON).content("{bad"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/households/not-a-uuid")).andExpect(status().isBadRequest());
  }

  @Test
  void mapsDomainErrorsToTheSharedEnvelope() throws Exception {
    when(service.get(any())).thenThrow(HouseholdException.notFound("The household does not exist."));
    mvc.perform(get("/api/v1/households/" + ID)).andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    when(service.close(any(), any())).thenThrow(HouseholdException.conflict("HOUSEHOLD_ACTIVE_RELATIONSHIPS", "x"));
    mvc.perform(post("/api/v1/households/" + UUID.fromString(ID) + "/close").contentType(MediaType.APPLICATION_JSON)
        .content("{\"closeReason\":\"moved\"}")).andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("HOUSEHOLD_ACTIVE_RELATIONSHIPS"));
    mvc.perform(post("/api/v1/households/" + ID + "/close").contentType(MediaType.APPLICATION_JSON)
        .content("{\"closeReason\":\"  \"}")).andExpect(status().isUnprocessableEntity());
  }

  @Test
  void invalidListQueriesReturn422() throws Exception {
    when(service.list(any())).thenThrow(new IllegalStateException("must not be reached with an invalid filter"));
    mvc.perform(get("/api/v1/households?size=0")).andExpect(status().isUnprocessableEntity());
    mvc.perform(get("/api/v1/households?sort=id,asc")).andExpect(status().isUnprocessableEntity());
  }
}
