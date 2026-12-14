package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.parking.ParkingFeeCode;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VehicleFeeRateResponse(
    UUID id,
    ParkingFeeCode feeCode,
    long rateVndPerVehicle,
    LocalDate effectiveFrom,
    LocalDate effectiveTo,
    Instant createdAt,
    Instant updatedAt) {}
