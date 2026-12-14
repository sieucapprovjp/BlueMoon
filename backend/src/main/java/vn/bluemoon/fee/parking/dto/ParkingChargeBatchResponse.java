package vn.bluemoon.fee.parking.dto;

import java.time.LocalDate;
import java.util.UUID;

public record ParkingChargeBatchResponse(
    UUID billingCycleId,
    LocalDate billingMonth,
    LocalDate dueDate,
    long chargeCount,
    long totalAmountDue) {}
