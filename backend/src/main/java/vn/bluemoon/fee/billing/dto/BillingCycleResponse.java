package vn.bluemoon.fee.billing.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BillingCycleResponse(
    UUID id,
    LocalDate billingMonth,
    LocalDate dueDate,
    Instant confirmedAt,
    long chargeCount,
    long totalAmountDue) {}
