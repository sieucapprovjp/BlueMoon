package vn.bluemoon.apartment.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.bluemoon.apartment.dto.ApartmentFilter;
import vn.bluemoon.apartment.dto.ApartmentListResponse;
import vn.bluemoon.apartment.dto.ApartmentRequest;
import vn.bluemoon.apartment.dto.ApartmentResponse;
import vn.bluemoon.common.dto.PageMetadata;
import vn.bluemoon.apartment.service.ApartmentConflictException;
import vn.bluemoon.apartment.service.ApartmentNotFoundException;
import vn.bluemoon.apartment.service.ApartmentService;
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.SecurityConfig;
import vn.bluemoon.config.RequestIdFilter;

@WithMockUser(roles = "STAFF")
@WebMvcTest(
    controllers = ApartmentController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = {
        "FRONTEND_ORIGIN=http://localhost:5173",
        "springdoc.api-docs.enabled=false"
    }
)
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class})
class ApartmentControllerTest {

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @MockitoBean ApartmentService service;

  private static final UUID ID = UUID.fromString("01940000-0000-7000-8000-000000000001");

  private static ApartmentResponse sample() {
    Instant now = Instant.parse("2026-10-24T00:00:00Z");
    return new ApartmentResponse(ID, "A101", (short) 1, new BigDecimal("72.50"), now, now, null);
  }

  // ---------- list ----------

  @Test
  void listReturnsPaginatedItems() throws Exception {
    var item = sample();
    var page = new PageImpl<>(List.of(item), Pageable.unpaged(), 1);
    when(service.list(any(ApartmentFilter.class), any(Pageable.class)))
        .thenReturn(new ApartmentListResponse(List.of(item), PageMetadata.from(page)));

    mvc.perform(get("/api/v1/apartments"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].id").value(ID.toString()))
        .andExpect(jsonPath("$.items[0].code").value("A101"))
        .andExpect(jsonPath("$.page.totalElements").value(1));
  }

  @Test
  void listPassesFiltersToService() throws Exception {
    when(service.list(any(ApartmentFilter.class), any(Pageable.class)))
        .thenReturn(new ApartmentListResponse(List.of(),
            new PageMetadata(0, 20, 0, 0)));

    mvc.perform(get("/api/v1/apartments")
            .param("code", "a1")
            .param("floor", "5")
            .param("status", "ACTIVE")
            .param("minArea", "50")
            .param("maxArea", "100"))
        .andExpect(status().isOk());

    var captor = ArgumentCaptor.forClass(ApartmentFilter.class);
    verify(service).list(captor.capture(), any(Pageable.class));
    var filter = captor.getValue();
    assertThat(filter.code()).isEqualTo("a1");
    assertThat(filter.floor()).isEqualTo((short) 5);
    assertThat(filter.status()).isEqualTo("ACTIVE");
    assertThat(filter.minArea()).isEqualByComparingTo(new BigDecimal("50"));
    assertThat(filter.maxArea()).isEqualByComparingTo(new BigDecimal("100"));
  }

  // ---------- get by id ----------

  @Test
  void getByIdReturnsApartment() throws Exception {
    when(service.getById(ID)).thenReturn(sample());

    mvc.perform(get("/api/v1/apartments/{id}", ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(ID.toString()))
        .andExpect(jsonPath("$.code").value("A101"));
  }

  @Test
  void getByIdNotFoundMapsTo404() throws Exception {
    when(service.getById(any(UUID.class)))
        .thenThrow(new ApartmentNotFoundException("apartment not found"));

    mvc.perform(get("/api/v1/apartments/{id}", UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }

  // ---------- create ----------

  @Test
  void createReturns201() throws Exception {
    var req = new ApartmentRequest("a101", (short) 1, new BigDecimal("72.50"));
    when(service.create(any(ApartmentRequest.class))).thenReturn(sample());

    mvc.perform(post("/api/v1/apartments")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(req)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.code").value("A101"));
  }

  @Test
  void createRejectsBlankCode() throws Exception {
    var req = new ApartmentRequest("", (short) 1, new BigDecimal("72.50"));

    mvc.perform(post("/api/v1/apartments")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(req)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
  }

  @Test
  void createRejectsFloorOutOfRange() throws Exception {
    var req = new ApartmentRequest("B202", (short) 31, new BigDecimal("72.50"));

    mvc.perform(post("/api/v1/apartments")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(req)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
  }

  @Test
  void createRejectsNonPositiveArea() throws Exception {
    var req = new ApartmentRequest("B202", (short) 2, BigDecimal.ZERO);

    mvc.perform(post("/api/v1/apartments")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(req)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
  }

  @Test
  void createDuplicateCodeMapsTo409() throws Exception {
    var req = new ApartmentRequest("A101", (short) 1, new BigDecimal("72.50"));
    when(service.create(any(ApartmentRequest.class)))
        .thenThrow(new ApartmentConflictException("code already exists"));

    mvc.perform(post("/api/v1/apartments")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(req)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("DATA_CONFLICT"));
  }

  // ---------- update ----------

  @Test
  void updateReturns200() throws Exception {
    var req = new ApartmentRequest("A101", (short) 2, new BigDecimal("80.00"));
    when(service.update(any(UUID.class), any(ApartmentRequest.class))).thenReturn(sample());

    mvc.perform(patch("/api/v1/apartments/{id}", ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(req)))
        .andExpect(status().isOk());
  }

  @Test
  void updateNotFoundMapsTo404() throws Exception {
    var req = new ApartmentRequest("A101", (short) 2, new BigDecimal("80.00"));
    when(service.update(any(UUID.class), any(ApartmentRequest.class)))
        .thenThrow(new ApartmentNotFoundException("apartment not found"));

    mvc.perform(patch("/api/v1/apartments/{id}", UUID.randomUUID())
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(req)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }

  @Test
  void updateConflictMapsTo409() throws Exception {
    var req = new ApartmentRequest("A102", (short) 2, new BigDecimal("80.00"));
    when(service.update(any(UUID.class), any(ApartmentRequest.class)))
        .thenThrow(new ApartmentConflictException("code already exists"));

    mvc.perform(patch("/api/v1/apartments/{id}", ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(req)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("DATA_CONFLICT"));
  }

  // ---------- retire ----------

  @Test
  void retireReturns200() throws Exception {
    Instant retired = Instant.parse("2026-10-24T12:00:00Z");
    var resp = new ApartmentResponse(ID, "A101", (short) 1, new BigDecimal("72.50"),
        retired, retired, retired);
    when(service.retire(ID)).thenReturn(resp);

    mvc.perform(post("/api/v1/apartments/{id}/retire", ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.retiredAt").exists());
  }

  @Test
  void retireNotFoundMapsTo404() throws Exception {
    when(service.retire(any(UUID.class)))
        .thenThrow(new ApartmentNotFoundException("apartment not found"));

    mvc.perform(post("/api/v1/apartments/{id}/retire", UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }

  @Test
  void retireAlreadyRetiredMapsTo409() throws Exception {
    when(service.retire(any(UUID.class)))
        .thenThrow(new ApartmentConflictException("already retired"));

    mvc.perform(post("/api/v1/apartments/{id}/retire", ID))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("DATA_CONFLICT"));
  }

  // ---------- restore ----------

  @Test
  void restoreReturns200WithoutRetiredAt() throws Exception {
    when(service.restore(ID)).thenReturn(sample());

    mvc.perform(post("/api/v1/apartments/{id}/restore", ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(ID.toString()))
        .andExpect(jsonPath("$.retiredAt").doesNotExist());
  }

  @Test
  void restoreNotFoundMapsTo404() throws Exception {
    when(service.restore(any(UUID.class)))
        .thenThrow(new ApartmentNotFoundException("apartment not found"));

    mvc.perform(post("/api/v1/apartments/{id}/restore", UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }

  @Test
  void restoreAlreadyActiveMapsTo409() throws Exception {
    when(service.restore(any(UUID.class)))
        .thenThrow(new ApartmentConflictException("already active"));

    mvc.perform(post("/api/v1/apartments/{id}/restore", ID))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("DATA_CONFLICT"));
  }
}
