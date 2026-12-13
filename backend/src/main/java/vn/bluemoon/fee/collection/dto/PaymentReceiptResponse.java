package vn.bluemoon.fee.collection.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.collection.ReceiptStatus;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentReceiptResponse(
    UUID id,
    String receiptNumber,
    long totalAmount,
    Instant paidAt,
    PaymentMethod paymentMethod,
    String paymentReference,
    String payerName,
    UUID payerPersonId,
    UUID collectedBy,
    String note,
    ReceiptStatus status,
    List<PaymentAllocationResponse> allocations,
    ReceiptReversalResponse reversal,
    Instant createdAt) {

  public PaymentReceiptResponse withAllocations(List<PaymentAllocationResponse> lines) {
    return new PaymentReceiptResponse(id, receiptNumber, totalAmount, paidAt, paymentMethod,
        paymentReference, payerName, payerPersonId, collectedBy, note, status, lines, reversal,
        createdAt);
  }
}
