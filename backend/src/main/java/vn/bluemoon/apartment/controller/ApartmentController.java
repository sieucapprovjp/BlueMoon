package vn.bluemoon.apartment.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.apartment.dto.ApartmentFilter;
import vn.bluemoon.apartment.dto.ApartmentListResponse;
import vn.bluemoon.apartment.dto.ApartmentRequest;
import vn.bluemoon.apartment.dto.ApartmentResponse;
import vn.bluemoon.apartment.service.ApartmentService;

@RestController
@RequestMapping("/api/v1/apartments")
@Tag(name = "Apartments")
public class ApartmentController {

  private final ApartmentService service;

  public ApartmentController(ApartmentService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listApartments", summary = "List apartments with pagination and filters")
  public ResponseEntity<ApartmentListResponse> list(
      @Parameter(description = "Zero-based page index") @PageableDefault(size = 20) Pageable pageable,
      @RequestParam(required = false) String code,
      @RequestParam(required = false) Short floor,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) BigDecimal minArea,
      @RequestParam(required = false) BigDecimal maxArea) {
    ApartmentFilter filter = new ApartmentFilter(code, floor, status, minArea, maxArea);
    return ResponseEntity.ok(service.list(filter, pageable));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getApartment", summary = "Get a single apartment by ID")
  public ResponseEntity<ApartmentResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.getById(id));
  }

  @PostMapping
  @Operation(operationId = "createApartment", summary = "Create a new apartment")
  public ResponseEntity<ApartmentResponse> create(@Valid @RequestBody ApartmentRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @PatchMapping("/{id}")
  @Operation(operationId = "updateApartment", summary = "Update an existing apartment")
  public ResponseEntity<ApartmentResponse> update(
      @PathVariable UUID id,
      @Valid @RequestBody ApartmentRequest request) {
    return ResponseEntity.ok(service.update(id, request));
  }

  @PostMapping("/{id}/retire")
  @Operation(operationId = "retireApartment", summary = "Retire an apartment")
  public ResponseEntity<ApartmentResponse> retire(@PathVariable UUID id) {
    return ResponseEntity.ok(service.retire(id));
  }

  @PostMapping("/{id}/restore")
  @Operation(operationId = "restoreApartment", summary = "Restore a retired apartment")
  public ResponseEntity<ApartmentResponse> restore(@PathVariable UUID id) {
    return ResponseEntity.ok(service.restore(id));
  }
}
