package vn.bluemoon.fee.parking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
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
import vn.bluemoon.fee.parking.dto.VehicleDeregisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleDetailResponse;
import vn.bluemoon.fee.parking.dto.VehicleListResponse;
import vn.bluemoon.fee.parking.dto.VehicleRegisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleResponse;
import vn.bluemoon.fee.parking.dto.VehicleUpdateRequest;
import vn.bluemoon.fee.parking.service.VehicleService;

@RestController
@RequestMapping("/api/v1/vehicles")
@Tag(name = "Vehicles")
public class VehicleController {
  private final VehicleService service;

  public VehicleController(VehicleService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listVehicles", summary = "List registered vehicles")
  public ResponseEntity<VehicleListResponse> list(
      @RequestParam(required = false) UUID householdId,
      @RequestParam(required = false) UUID apartmentId,
      @RequestParam(required = false) String vehicleType,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate activeOn,
      @RequestParam(required = false) String plate,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(service.list(householdId, apartmentId, vehicleType, status, activeOn,
        plate, pageable));
  }

  @PostMapping
  @Operation(operationId = "registerVehicle", summary = "Register a vehicle for a household")
  public ResponseEntity<VehicleResponse> register(@Valid @RequestBody VehicleRegisterRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.register(request));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getVehicle", summary = "Get one vehicle with its registration history")
  public ResponseEntity<VehicleDetailResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }

  @PatchMapping("/{id}")
  @Operation(operationId = "updateVehicle", summary = "Correct a vehicle")
  public ResponseEntity<VehicleResponse> update(@PathVariable UUID id,
      @Valid @RequestBody VehicleUpdateRequest request) {
    return ResponseEntity.ok(service.update(id, request));
  }

  @PostMapping("/{id}/deregister")
  @Operation(operationId = "deregisterVehicle", summary = "End the open registration of a vehicle")
  public ResponseEntity<VehicleResponse> deregister(@PathVariable UUID id,
      @Valid @RequestBody VehicleDeregisterRequest request) {
    return ResponseEntity.ok(service.deregister(id, request));
  }
}
