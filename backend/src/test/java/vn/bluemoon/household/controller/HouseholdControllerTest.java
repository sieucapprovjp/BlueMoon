package vn.bluemoon.household.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import vn.bluemoon.household.dto.HouseholdCreateRequest;
import vn.bluemoon.household.dto.HouseholdDetailResponse;
import vn.bluemoon.household.dto.HouseholdMemberAddRequest;
import vn.bluemoon.household.service.HouseholdConflictException;
import vn.bluemoon.household.service.HouseholdNotFoundException;
import vn.bluemoon.household.service.HouseholdService;
import vn.bluemoon.household.service.HouseholdValidationException;

@SpringBootTest
@AutoConfigureMockMvc
class HouseholdControllerTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper mapper;
  @MockBean HouseholdService service;

  @Test
  void create_returns201_withBody() throws Exception {
    UUID headId = UUID.randomUUID();
    HouseholdCreateRequest request = new HouseholdCreateRequest(headId, LocalDate.now(), List.of());

    HouseholdDetailResponse body = new HouseholdDetailResponse(
        UUID.randomUUID(), "ACTIVE", null, null, 1L, List.of(),
        java.time.Instant.now(), java.time.Instant.now(), null, null);
    when(service.create(any())).thenReturn(body);

    mockMvc.perform(post("/api/v1/households")
            .contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(request)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andExpect(jsonPath("$.activeMemberCount").value(1));
  }

  @Test
  void get_returns404_whenMissing() throws Exception {
    UUID id = UUID.randomUUID();
    when(service.getById(id)).thenThrow(new HouseholdNotFoundException(id));

    mockMvc.perform(get("/api/v1/households/{id}", id))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }

  @Test
  void addMember_returns409_whenOverlap() throws Exception {
    UUID householdId = UUID.randomUUID();
    HouseholdMemberAddRequest request = new HouseholdMemberAddRequest(
        UUID.randomUUID(), LocalDate.now(), false);

    when(service.addMember(eq(householdId), any()))
        .thenThrow(new HouseholdConflictException(
            "HOUSEHOLD_MEMBERSHIP_OVERLAP", "Overlap"));

    mockMvc.perform(post("/api/v1/households/{id}/members", householdId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(request)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("HOUSEHOLD_MEMBERSHIP_OVERLAP"));
  }

  @Test
  void addMember_returns422_whenInvalidPayload() throws Exception {
    UUID householdId = UUID.randomUUID();
    // missing personId / startDate -> @NotNull violation
    String payload = "{}";

    mockMvc.perform(post("/api/v1/households/{id}/members", householdId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(payload))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
  }

  @Test
  void close_returns409_whenActiveRelationships() throws Exception {
    UUID householdId = UUID.randomUUID();
    String payload = "{\"closeReason\":\"Moved out\"}";

    when(service.close(eq(householdId), any()))
        .thenThrow(new HouseholdConflictException(
            "HOUSEHOLD_ACTIVE_RELATIONSHIPS", "Still open"));

    mockMvc.perform(post("/api/v1/households/{id}/close", householdId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("HOUSEHOLD_ACTIVE_RELATIONSHIPS"));
  }

  @Test
  void close_returns200_whenClosed() throws Exception {
    UUID householdId = UUID.randomUUID();
    String payload = "{\"closeReason\":\"Moved out\"}";

    HouseholdDetailResponse body = new HouseholdDetailResponse(
        householdId, "CLOSED", null, null, 0L, List.of(),
        java.time.Instant.now(), java.time.Instant.now(),
        java.time.Instant.now(), "Moved out");
    when(service.close(eq(householdId), any())).thenReturn(body);

    mockMvc.perform(post("/api/v1/households/{id}/close", householdId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(payload))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CLOSED"))
        .andExpect(jsonPath("$.closeReason").value("Moved out"));
  }

  @Test
  void close_returns422_whenReasonBlank() throws Exception {
    UUID householdId = UUID.randomUUID();
    String payload = "{\"closeReason\":\"   \"}";

    mockMvc.perform(post("/api/v1/households/{id}/close", householdId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(payload))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
  }
}