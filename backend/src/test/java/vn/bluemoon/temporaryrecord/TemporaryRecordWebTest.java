package vn.bluemoon.temporaryrecord;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import vn.bluemoon.temporaryrecord.controller.TemporaryAbsenceController;
import vn.bluemoon.temporaryrecord.controller.TemporaryResidenceController;
import vn.bluemoon.temporaryrecord.controller.TemporaryRecordExceptionHandler;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordException;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordService;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = {TemporaryAbsenceController.class, TemporaryResidenceController.class},
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, TemporaryRecordExceptionHandler.class})
class TemporaryRecordWebTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @MockitoBean TemporaryRecordService service;

  private Map<String, Object> valid(String kind) {
    Map<String, Object> body = new LinkedHashMap<>(Map.of(
        "personId", UUID.randomUUID(), "householdId", UUID.randomUUID(),
        "startDate", "2026-11-10", "expectedEndDate", "2026-11-20", "reason", "Family visit"));
    body.put(kind.equals("absences") ? "destination" : "previousLocation", "Hà Nội");
    if (kind.equals("residences")) body.put("apartmentId", UUID.randomUUID());
    return body;
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void rejectsMissingRequiredFieldsAndBlankText(String kind) throws Exception {
    Map<String, Object> valid = valid(kind);
    for (String field : valid.keySet()) {
      Map<String, Object> body = new LinkedHashMap<>(valid);
      body.remove(field);
      mvc.perform(post("/api/v1/temporary-" + kind).contentType(MediaType.APPLICATION_JSON)
          .content(json.writeValueAsBytes(body))).andExpect(status().isUnprocessableEntity())
          .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }
    for (String field : new String[] {"reason", kind.equals("absences") ? "destination" : "previousLocation"}) {
      var body = valid(kind); body.put(field, " \t\n");
      mvc.perform(post("/api/v1/temporary-" + kind).contentType(MediaType.APPLICATION_JSON)
          .content(json.writeValueAsBytes(body))).andExpect(status().isUnprocessableEntity());
    }
    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void rejectsClientSuppliedLifecycleAuditAndUnknownFields(String kind) throws Exception {
    for (String field : new String[] {"id", "status", "actualEndDate", "cancelledAt", "createdAt",
        "createdBy", "updatedBy", "effectivePeriod", "knownFieldsOnly", "unexpected"}) {
      var body = valid(kind); body.put(field, "client-value");
      mvc.perform(post("/api/v1/temporary-" + kind).contentType(MediaType.APPLICATION_JSON)
          .content(json.writeValueAsBytes(body))).andExpect(status().isUnprocessableEntity())
          .andExpect(jsonPath("$.error.details[0].field").doesNotExist());
    }
    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void malformedTypesDatesAndJsonReturn400(String kind) throws Exception {
    String path = "/api/v1/temporary-" + kind;
    for (Object date : new Object[] {"2026-02-30", "0000-01-01", "20/11/2026", "2026-11-20T00:00:00Z", new int[] {2026, 11, 20}}) {
      var body = valid(kind); body.put("startDate", date);
      mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)))
          .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
    }
    mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{"))
        .andExpect(status().isBadRequest());
    for (String query : new String[] {"page=abc", "personId=not-a-uuid", "dateFrom=2026-02-30", "dateTo=yesterday"}) {
      mvc.perform(get(path + "?" + query)).andExpect(status().isBadRequest());
    }
    mvc.perform(post(path + "/not-a-uuid/cancel")).andExpect(status().isBadRequest());
    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void doesNotCoerceNumbersOrBooleansIntoText(String kind) throws Exception {
    for (String field : new String[] {"reason", kind.equals("absences") ? "destination" : "previousLocation"}) {
      for (Object value : new Object[] {123, true}) {
        var body = valid(kind); body.put(field, value);
        mvc.perform(post("/api/v1/temporary-" + kind).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(body))).andExpect(status().isBadRequest());
      }
    }
    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void invalidListValuesReturn422RatherThanSilentlyClamping(String kind) throws Exception {
    for (String query : new String[] {"page=-1", "size=0", "size=101", "status=ACTIVE",
        "sort=status,asc", "sort=startDate,ASC", "sort=startDate,asc,id,asc", "sort=startDate",
        "dateFrom=2026-11-20&dateTo=2026-11-20", "dateFrom=2026-11-21&dateTo=2026-11-20"}) {
      mvc.perform(get("/api/v1/temporary-" + kind + "?" + query))
          .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }
    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void endRequiresOnlyActualEndDate(String kind) throws Exception {
    String path = "/api/v1/temporary-" + kind + "/" + UUID.randomUUID() + "/end";
    mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnprocessableEntity());
    mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
        .content("{\"actualEndDate\":\"2026-11-20\",\"status\":\"CANCELLED\"}"))
        .andExpect(status().isUnprocessableEntity());
    mvc.perform(post(path)).andExpect(status().isBadRequest());
    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void featureErrorsUseSharedEnvelopeAndRequestId(String kind) throws Exception {
    org.mockito.Mockito.when(service.cancel(any(), any())).thenThrow(TemporaryRecordException.stateConflict());
    mvc.perform(post("/api/v1/temporary-" + kind + "/" + UUID.randomUUID() + "/cancel"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("TEMPORARY_RECORD_STATE_CONFLICT"))
        .andExpect(jsonPath("$.error.requestId").isNotEmpty());
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void updateRejectsBlankTextIdentityLifecycleAndUnknownFields(String kind) throws Exception {
    String path = "/api/v1/temporary-" + kind + "/" + UUID.randomUUID();
    String place = kind.equals("absences") ? "destination" : "previousLocation";
    for (String field : new String[] {"reason", place}) {
      mvc.perform(patch(path).contentType(MediaType.APPLICATION_JSON).content("{\"" + field + "\":\" \\t\"}"))
          .andExpect(status().isUnprocessableEntity());
    }
    for (String field : new String[] {"personId", "householdId", "apartmentId", "status", "actualEndDate",
        "id", "createdBy", "unexpected"}) {
      mvc.perform(patch(path).contentType(MediaType.APPLICATION_JSON)
          .content("{\"reason\":\"ok\",\"" + field + "\":\"x\"}")).andExpect(status().isUnprocessableEntity());
    }
    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void updateReturns400ForNullsBadDatesAndMalformedIds(String kind) throws Exception {
    String path = "/api/v1/temporary-" + kind + "/" + UUID.randomUUID();
    for (String body : new String[] {"{\"reason\":null}", "{\"startDate\":null}", "{\"startDate\":\"2026-02-30\"}",
        "{\"reason\":123}", "{"}) {
      mvc.perform(patch(path).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
    }
    mvc.perform(patch("/api/v1/temporary-" + kind + "/not-a-uuid").contentType(MediaType.APPLICATION_JSON)
        .content("{\"reason\":\"ok\"}")).andExpect(status().isBadRequest());
    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"absences", "residences"})
  void updateAcceptsAPartialBodyAndRequiresAuthentication(String kind) throws Exception {
    String path = "/api/v1/temporary-" + kind + "/" + UUID.randomUUID();
    org.mockito.Mockito.when(service.update(any(), any(), any()))
        .thenThrow(TemporaryRecordException.stateConflict());
    mvc.perform(patch(path).contentType(MediaType.APPLICATION_JSON).content("{\"expectedEndDate\":\"2026-11-30\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("TEMPORARY_RECORD_STATE_CONFLICT"));
  }
}
