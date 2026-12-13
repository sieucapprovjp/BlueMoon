package vn.bluemoon.fee.collection.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.collection.ReceiptStatus;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContributionReceiptResponse(
    UUID id,
    String receiptNumber,
    UUID campaignId,
    String campaignName,
    UUID householdId,
    UUID householdOccupancyId,
    UUID apartmentId,
    String apartmentCode,
    long amount,
    Instant paidAt,
    PaymentMethod paymentMethod,
    String paymentReference,
    String payerName,
    UUID payerPersonId,
    UUID collectedBy,
    String note,
    ReceiptStatus status,
    ReceiptReversalResponse reversal,
    Instant createdAt) {}
