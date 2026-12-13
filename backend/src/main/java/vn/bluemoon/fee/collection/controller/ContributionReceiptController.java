package vn.bluemoon.fee.collection.controller;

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
import vn.bluemoon.fee.collection.dto.ContributionReceiptCreateRequest;
import vn.bluemoon.fee.collection.dto.ContributionReceiptListResponse;
import vn.bluemoon.fee.collection.dto.ContributionReceiptResponse;
import vn.bluemoon.fee.collection.dto.ReceiptReverseRequest;
import vn.bluemoon.fee.collection.service.ContributionReceiptService;

@RestController
@RequestMapping("/api/v1/contribution-receipts")
@Tag(name = "Contribution Receipts")
public class ContributionReceiptController {
  private final ContributionReceiptService service;

  public ContributionReceiptController(ContributionReceiptService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listContributionReceipts", summary = "List voluntary-contribution receipts")
  public ResponseEntity<ContributionReceiptListResponse> list(
      @RequestParam(required = false) String receiptNumber,
      @RequestParam(required = false) UUID campaignId,
      @RequestParam(required = false) UUID householdId,
      @RequestParam(required = false) String paymentMethod,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidTo,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(service.list(receiptNumber, campaignId, householdId, paymentMethod,
        status, paidFrom, paidTo, pageable));
  }

  @PostMapping
  @Operation(operationId = "createContributionReceipt", summary = "Record a voluntary-contribution receipt")
  public ResponseEntity<ContributionReceiptResponse> create(
      @Valid @RequestBody ContributionReceiptCreateRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getContributionReceipt", summary = "Get one voluntary-contribution receipt")
  public ResponseEntity<ContributionReceiptResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }

  @PostMapping("/{id}/reverse")
  @Operation(operationId = "reverseContributionReceipt", summary = "Reverse a voluntary-contribution receipt")
  public ResponseEntity<ContributionReceiptResponse> reverse(@PathVariable UUID id,
      @Valid @RequestBody ReceiptReverseRequest request) {
    return ResponseEntity.ok(service.reverse(id, request));
  }
}
