package vn.bluemoon.fee.billing.controller;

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
import vn.bluemoon.fee.billing.dto.MandatoryChargeListResponse;
import vn.bluemoon.fee.billing.dto.MandatoryChargeResponse;
import vn.bluemoon.fee.billing.service.MandatoryChargeService;

@RestController
@RequestMapping("/api/v1/mandatory-charges")
@Tag(name = "Mandatory Charges")
public class MandatoryChargeController {
  private final MandatoryChargeService service;

  public MandatoryChargeController(MandatoryChargeService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listMandatoryCharges", summary = "List mandatory charges")
  public ResponseEntity<MandatoryChargeListResponse> list(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate billingMonth,
      @RequestParam(required = false) String feeCode,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String paymentStatus,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(
        service.list(billingMonth, feeCode, status, paymentStatus, pageable));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getMandatoryCharge", summary = "Get one mandatory charge")
  public ResponseEntity<MandatoryChargeResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }

  @PostMapping("/{id}/void")
  @Operation(operationId = "voidMandatoryCharge", summary = "Void an active mandatory charge")
  public ResponseEntity<MandatoryChargeResponse> voidCharge(@PathVariable UUID id,
      @Valid @RequestBody ChargeVoidRequest request) {
    return ResponseEntity.ok(service.voidCharge(id, request));
  }

  @PostMapping("/{id}/replacement")
  @Operation(operationId = "createReplacementCharge", summary = "Recreate a voided mandatory charge")
  public ResponseEntity<MandatoryChargeResponse> createReplacement(@PathVariable UUID id) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.createReplacement(id));
  }
}
