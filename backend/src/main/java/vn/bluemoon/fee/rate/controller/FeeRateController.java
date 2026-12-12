package vn.bluemoon.fee.rate.controller;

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
import vn.bluemoon.fee.rate.dto.FeeRateCloseRequest;
import vn.bluemoon.fee.rate.dto.FeeRateListResponse;
import vn.bluemoon.fee.rate.dto.FeeRateRequest;
import vn.bluemoon.fee.rate.dto.FeeRateResponse;
import vn.bluemoon.fee.rate.service.FeeRateService;

@RestController
@RequestMapping("/api/v1/fee-rates")
@Tag(name = "Fee Rates")
public class FeeRateController {
  private final FeeRateService service;

  public FeeRateController(FeeRateService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listFeeRates", summary = "List effective-dated fee rates")
  public ResponseEntity<FeeRateListResponse> list(
      @RequestParam(required = false) String feeCode,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveMonth,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(service.list(feeCode, effectiveMonth, pageable));
  }

  @PostMapping
  @Operation(operationId = "createFeeRate", summary = "Create an effective-dated fee rate")
  public ResponseEntity<FeeRateResponse> create(@Valid @RequestBody FeeRateRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getFeeRate", summary = "Get one fee rate")
  public ResponseEntity<FeeRateResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }

  @PostMapping("/{id}/close")
  @Operation(operationId = "closeFeeRate", summary = "Close an open-ended fee rate")
  public ResponseEntity<FeeRateResponse> close(@PathVariable UUID id,
      @Valid @RequestBody FeeRateCloseRequest request) {
    return ResponseEntity.ok(service.close(id, request));
  }
}
