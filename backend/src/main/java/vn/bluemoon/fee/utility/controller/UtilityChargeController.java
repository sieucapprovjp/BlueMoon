package vn.bluemoon.fee.utility.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.fee.utility.dto.UtilityChargeListResponse;
import vn.bluemoon.fee.utility.dto.UtilityChargeResponse;
import vn.bluemoon.fee.utility.service.UtilityChargeService;

@RestController
@RequestMapping("/api/v1/utility-charges")
@Tag(name = "Utility Charges")
public class UtilityChargeController {
  private final UtilityChargeService service;

  public UtilityChargeController(UtilityChargeService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listUtilityCharges", summary = "List utility charges")
  public ResponseEntity<UtilityChargeListResponse> list(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate serviceMonth,
      @RequestParam(required = false) String utilityType,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String paymentStatus,
      @RequestParam(required = false) UUID apartmentId,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(service.list(serviceMonth, utilityType, status, paymentStatus, apartmentId, pageable));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getUtilityCharge", summary = "Get one utility charge")
  public ResponseEntity<UtilityChargeResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }
}
