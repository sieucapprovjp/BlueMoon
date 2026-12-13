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
import vn.bluemoon.fee.collection.dto.PaymentReceiptCreateRequest;
import vn.bluemoon.fee.collection.dto.PaymentReceiptListResponse;
import vn.bluemoon.fee.collection.dto.PaymentReceiptResponse;
import vn.bluemoon.fee.collection.dto.ReceiptReverseRequest;
import vn.bluemoon.fee.collection.service.PaymentReceiptService;

@RestController
@RequestMapping("/api/v1/payment-receipts")
@Tag(name = "Payment Receipts")
public class PaymentReceiptController {
  private final PaymentReceiptService service;

  public PaymentReceiptController(PaymentReceiptService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listPaymentReceipts", summary = "List mandatory-fee payment receipts")
  public ResponseEntity<PaymentReceiptListResponse> list(
      @RequestParam(required = false) String receiptNumber,
      @RequestParam(required = false) String paymentMethod,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidTo,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(
        service.list(receiptNumber, paymentMethod, status, paidFrom, paidTo, pageable));
  }

  @PostMapping
  @Operation(operationId = "createPaymentReceipt", summary = "Record a mandatory-fee receipt")
  public ResponseEntity<PaymentReceiptResponse> create(
      @Valid @RequestBody PaymentReceiptCreateRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getPaymentReceipt", summary = "Get one mandatory-fee receipt")
  public ResponseEntity<PaymentReceiptResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }

  @PostMapping("/{id}/reverse")
  @Operation(operationId = "reversePaymentReceipt", summary = "Reverse a mandatory-fee receipt")
  public ResponseEntity<PaymentReceiptResponse> reverse(@PathVariable UUID id,
      @Valid @RequestBody ReceiptReverseRequest request) {
    return ResponseEntity.ok(service.reverse(id, request));
  }
}
