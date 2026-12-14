package vn.bluemoon.fee.utility.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.utility.UtilityType;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UtilityChargeResponse(
    UUID id,
    UUID utilityNoticeId,
    UUID apartmentId,
    String apartmentCode,
    UUID ownerPersonId,
    UtilityType utilityType,
    LocalDate serviceMonth,
    String provider,
    LocalDate dueDate,
    long amountDue,
    MandatoryChargeLifecycleStatus lifecycleStatus,
    MandatoryChargePaymentStatus paymentStatus,
    long paidAmount,
    long outstandingAmount,
    Instant voidedAt,
    String voidReason,
    Instant createdAt) {}
