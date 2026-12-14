package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.parking.ParkingFeeCode;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ParkingChargeResponse(
    UUID id,
    UUID billingCycleId,
    LocalDate billingMonth,
    LocalDate dueDate,
    UUID vehicleRegistrationId,
    String plateNumber,
    UUID householdId,
    UUID apartmentId,
    String apartmentCode,
    UUID ownerPersonId,
    UUID vehicleFeeRateId,
    ParkingFeeCode feeCode,
    long rateVndPerVehicle,
    long amountDue,
    MandatoryChargeLifecycleStatus lifecycleStatus,
    MandatoryChargePaymentStatus paymentStatus,
    long paidAmount,
    long outstandingAmount,
    UUID replacesChargeId,
    Instant voidedAt,
    String voidReason,
    Instant createdAt) {}
