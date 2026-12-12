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
import vn.bluemoon.fee.billing.dto.BillingCycleConfirmRequest;
import vn.bluemoon.fee.billing.dto.BillingCycleListResponse;
import vn.bluemoon.fee.billing.dto.BillingCyclePreviewResponse;
import vn.bluemoon.fee.billing.dto.BillingCycleResponse;
import vn.bluemoon.fee.billing.service.BillingCycleService;

@RestController
@RequestMapping("/api/v1/billing-cycles")
@Tag(name = "Billing Cycles")
public class BillingCycleController {
  private final BillingCycleService service;

  public BillingCycleController(BillingCycleService service) {
    this.service = service;
  }

  @GetMapping("/preview")
  @Operation(operationId = "previewBillingCycle", summary = "Preview a monthly billing cycle")
  public ResponseEntity<BillingCyclePreviewResponse> preview(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate month) {
    return ResponseEntity.ok(service.preview(month));
  }

  @GetMapping
  @Operation(operationId = "listBillingCycles", summary = "List confirmed billing cycles")
  public ResponseEntity<BillingCycleListResponse> list(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate monthFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate monthTo,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(service.list(monthFrom, monthTo, pageable));
  }

  @PostMapping
  @Operation(operationId = "confirmBillingCycle", summary = "Confirm a monthly billing cycle")
  public ResponseEntity<BillingCycleResponse> confirm(
      @Valid @RequestBody BillingCycleConfirmRequest request) {
    BillingCycleService.Confirmation confirmation = service.confirm(request);
    return ResponseEntity.status(confirmation.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(confirmation.cycle());
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getBillingCycle", summary = "Get one billing cycle")
  public ResponseEntity<BillingCycleResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }
}
