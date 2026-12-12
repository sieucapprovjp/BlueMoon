package vn.bluemoon.fee.rate.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.rate.FeeCode;

public record FeeRateResponse(
    UUID id,
    FeeCode feeCode,
    long rateVndPerSquareMeter,
    LocalDate effectiveFrom,
    LocalDate effectiveTo,
    Instant createdAt,
    Instant updatedAt) {}
