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
import vn.bluemoon.fee.billing.dto.ChargeVoidRequest;
import vn.bluemoon.fee.parking.dto.ParkingChargeBatchResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeConfirmRequest;
import vn.bluemoon.fee.parking.dto.ParkingChargeListResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargePreviewResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeResponse;
import vn.bluemoon.fee.parking.service.ParkingBillingService;
import vn.bluemoon.fee.parking.service.ParkingChargeService;

@RestController
@RequestMapping("/api/v1/parking-charges")
@Tag(name = "Parking Charges")
public class ParkingChargeController {
  private final ParkingBillingService billing;
  private final ParkingChargeService charges;

  public ParkingChargeController(ParkingBillingService billing, ParkingChargeService charges) {
    this.billing = billing;
    this.charges = charges;
  }

  @GetMapping("/preview")
  @Operation(operationId = "previewParkingCharges", summary = "Preview a month of parking charges")
  public ResponseEntity<ParkingChargePreviewResponse> preview(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate month) {
    return ResponseEntity.ok(billing.preview(month));
  }

  @GetMapping
  @Operation(operationId = "listParkingCharges", summary = "List parking charges")
  public ResponseEntity<ParkingChargeListResponse> list(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate billingMonth,
      @RequestParam(required = false) String feeCode,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String paymentStatus,
      @RequestParam(required = false) UUID apartmentId,
      @RequestParam(required = false) UUID householdId,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(charges.list(billingMonth, feeCode, status, paymentStatus, apartmentId,
        householdId, pageable));
  }

  @PostMapping
  @Operation(operationId = "confirmParkingCharges", summary = "Confirm a month of parking charges")
  public ResponseEntity<ParkingChargeBatchResponse> confirm(
      @Valid @RequestBody ParkingChargeConfirmRequest request) {
    ParkingBillingService.Confirmation confirmation = billing.confirm(request);
    return ResponseEntity.status(confirmation.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(confirmation.batch());
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getParkingCharge", summary = "Get one parking charge")
  public ResponseEntity<ParkingChargeResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(charges.get(id));
  }

  @PostMapping("/{id}/void")
  @Operation(operationId = "voidParkingCharge", summary = "Void an active parking charge")
  public ResponseEntity<ParkingChargeResponse> voidCharge(@PathVariable UUID id,
      @Valid @RequestBody ChargeVoidRequest request) {
    return ResponseEntity.ok(charges.voidCharge(id, request));
  }

  @PostMapping("/{id}/replacement")
  @Operation(operationId = "createReplacementParkingCharge", summary = "Recreate a voided parking charge")
  public ResponseEntity<ParkingChargeResponse> replacement(@PathVariable UUID id) {
    return ResponseEntity.status(HttpStatus.CREATED).body(charges.createReplacement(id));
  }
}
