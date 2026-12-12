package vn.bluemoon.fee.billing.dto;

import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.rate.FeeCode;

public record BillingRateSnapshot(
    FeeCode feeCode,
    UUID feeRateId,
    long rateVndPerSquareMeter,
    LocalDate effectiveFrom) {}
