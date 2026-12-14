package vn.bluemoon.fee.utility.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
    UUID ownerPersonId,
    UtilityType utilityType,
    LocalDate serviceMonth,
    String provider,
    String providerReference,
    long amount,
    @JsonInclude(JsonInclude.Include.ALWAYS) Long readingFrom,
    @JsonInclude(JsonInclude.Include.ALWAYS) Long readingTo,
    MandatoryChargeLifecycleStatus lifecycleStatus,
    UUID utilityChargeId,
    UUID replacesNoticeId,
    String voidReason,
    Instant createdAt) {}
