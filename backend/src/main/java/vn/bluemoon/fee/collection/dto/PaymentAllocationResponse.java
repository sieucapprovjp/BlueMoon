package vn.bluemoon.fee.collection.dto;

import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.rate.FeeCode;

public record PaymentAllocationResponse(
    UUID id,
    UUID mandatoryChargeId,
    UUID apartmentId,
    String apartmentCode,
    LocalDate billingMonth,
    FeeCode feeCode,
    long amount) {}
