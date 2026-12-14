package vn.bluemoon.fee.parking.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.VehicleType;

/** Computed preview of one month of parking charges; nothing here is persisted. */
public record ParkingChargePreviewResponse(
    LocalDate month,
    List<Rate> rates,
    List<Total> totals,
    List<Line> items,
    List<Warning> warnings) {

  public record Rate(ParkingFeeCode feeCode, UUID vehicleFeeRateId, long rateVndPerVehicle) {}

  public record Total(ParkingFeeCode feeCode, long vehicleCount, long totalAmount) {}

  public record Line(
      UUID vehicleRegistrationId,
      String plateNumber,
      VehicleType vehicleType,
      UUID householdId,
      UUID apartmentId,
      String apartmentCode,
      UUID ownerPersonId,
      ParkingFeeCode feeCode,
      UUID vehicleFeeRateId,
      long rateVndPerVehicle,
      long amountDue) {}

  public enum WarningCode {
    APARTMENT_WITHOUT_OWNER,
    HOUSEHOLD_WITHOUT_OCCUPANCY
  }

  @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
  public record Warning(WarningCode code, UUID vehicleRegistrationId, String plateNumber,
      String apartmentCode) {}
}
