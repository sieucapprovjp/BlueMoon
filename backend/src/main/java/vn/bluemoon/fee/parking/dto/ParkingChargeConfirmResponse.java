package vn.bluemoon.fee.parking.dto;

import java.time.LocalDate;
import java.util.List;

public record ParkingChargeConfirmResponse(
    LocalDate billingMonth,
    long chargeCount,
    long totalAmountDue,
    List<ParkingChargeResponse> items) {}
