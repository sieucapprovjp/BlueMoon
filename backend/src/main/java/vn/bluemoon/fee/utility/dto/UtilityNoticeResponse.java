package vn.bluemoon.fee.utility.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.utility.UtilityType;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UtilityNoticeResponse(
    UUID id,
    UUID apartmentId,
    String apartmentCode,
    UtilityType utilityType,
    LocalDate serviceMonth,
    String provider,
    String providerReference,
    long amountVnd,
    LocalDate dueDate,
    BigDecimal readingFrom,
    BigDecimal readingTo,
    MandatoryChargeLifecycleStatus lifecycleStatus,
    UUID replacesNoticeId,
    UUID chargeId,
    Instant voidedAt,
    String voidReason,
    Instant createdAt) {}
