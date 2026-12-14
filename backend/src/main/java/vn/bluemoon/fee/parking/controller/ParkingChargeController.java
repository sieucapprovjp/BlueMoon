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
import vn.bluemoon.fee.parking.dto.ParkingChargeConfirmResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeListResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeMonthRequest;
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

  @PostMapping("/preview")
  @Operation(operationId = "previewParkingCharges", summary = "Preview parking charges for a month")
  public ResponseEntity<ParkingChargePreviewResponse> preview(
      @Valid @RequestBody ParkingChargeMonthRequest request) {
    return ResponseEntity.ok(billing.preview(request.getBillingMonth()));
  }

  @PostMapping("/confirm")
  @Operation(operationId = "confirmParkingCharges", summary = "Confirm parking charges for a month")
  public ResponseEntity<ParkingChargeConfirmResponse> confirm(
      @Valid @RequestBody ParkingChargeMonthRequest request) {
    ParkingBillingService.Confirmation confirmation = billing.confirm(request.getBillingMonth());
    return ResponseEntity.status(confirmation.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(confirmation.body());
  }

  @GetMapping
  @Operation(operationId = "listParkingCharges", summary = "List parking charges")
  public ResponseEntity<ParkingChargeListResponse> list(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate billingMonth,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) UUID apartmentId,
      @RequestParam(required = false) UUID householdId,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(charges.list(billingMonth, status, apartmentId, householdId, pageable));
  }

  @PostMapping("/{id}/void")
  @Operation(operationId = "voidParkingCharge", summary = "Void an unallocated parking charge")
  public ResponseEntity<ParkingChargeResponse> voidCharge(@PathVariable UUID id,
      @Valid @RequestBody ChargeVoidRequest request) {
    return ResponseEntity.ok(charges.voidCharge(id, request.getReason()));
  }

  @PostMapping("/{id}/replace")
  @Operation(operationId = "replaceParkingCharge", summary = "Atomically replace a parking charge")
  public ResponseEntity<ParkingChargeResponse> replace(@PathVariable UUID id,
      @Valid @RequestBody ChargeVoidRequest request) {
    ParkingChargeService.Replacement replacement = charges.replace(id, request.getReason());
    return ResponseEntity.status(replacement.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(replacement.charge());
  }
}
