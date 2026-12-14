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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.fee.parking.dto.VehicleFeeRateListResponse;
import vn.bluemoon.fee.parking.dto.VehicleFeeRateRequest;
import vn.bluemoon.fee.parking.dto.VehicleFeeRateResponse;
import vn.bluemoon.fee.parking.service.VehicleFeeRateService;
import vn.bluemoon.fee.rate.dto.FeeRateCloseRequest;

@RestController
@RequestMapping("/api/v1/vehicle-fee-rates")
@Tag(name = "Vehicle Fee Rates")
public class VehicleFeeRateController {
  private final VehicleFeeRateService service;

  public VehicleFeeRateController(VehicleFeeRateService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listVehicleFeeRates", summary = "List effective-dated parking rates")
  public ResponseEntity<VehicleFeeRateListResponse> list(
      @RequestParam(required = false) String feeCode,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveMonth,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(service.list(feeCode, effectiveMonth, pageable));
  }

  @PostMapping
  @Operation(operationId = "createVehicleFeeRate", summary = "Create an effective-dated parking rate")
  public ResponseEntity<VehicleFeeRateResponse> create(@Valid @RequestBody VehicleFeeRateRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @PostMapping("/{id}/close")
  @Operation(operationId = "closeVehicleFeeRate", summary = "Close an open-ended parking rate")
  public ResponseEntity<VehicleFeeRateResponse> close(@PathVariable UUID id,
      @Valid @RequestBody FeeRateCloseRequest request) {
    return ResponseEntity.ok(service.close(id, request));
  }
}
