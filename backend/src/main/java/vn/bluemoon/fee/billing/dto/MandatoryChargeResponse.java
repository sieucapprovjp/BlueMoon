package vn.bluemoon.fee.billing.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.rate.FeeCode;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MandatoryChargeResponse(
    UUID id,
    UUID billingCycleId,
    LocalDate billingMonth,
    LocalDate dueDate,
    UUID apartmentId,
    String apartmentCode,
    UUID ownerPersonId,
    UUID feeRateId,
    FeeCode feeCode,
    BigDecimal areaSquareMeters,
    long rateVndPerSquareMeter,
    long amountDue,
    MandatoryChargeLifecycleStatus lifecycleStatus,
    MandatoryChargePaymentStatus paymentStatus,
    long paidAmount,
    long outstandingAmount,
    UUID replacesChargeId,
    Instant voidedAt,
    String voidReason,
    Instant createdAt) {}
