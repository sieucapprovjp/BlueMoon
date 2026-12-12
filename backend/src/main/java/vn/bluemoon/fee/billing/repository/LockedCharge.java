package vn.bluemoon.fee.billing.repository;

import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.rate.FeeCode;

public record LockedCharge(
    UUID id,
    UUID billingCycleId,
    LocalDate billingMonth,
    UUID apartmentId,
    UUID ownerPersonId,
    UUID feeRateId,
    FeeCode feeCode,
    MandatoryChargeLifecycleStatus status) {}
