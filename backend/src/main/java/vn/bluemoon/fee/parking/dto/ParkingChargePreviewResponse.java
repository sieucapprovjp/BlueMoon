package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.bluemoon.fee.billing.dto.BillingPreviewWarning;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.VehicleType;

/** Computed preview of one month of parking charges; nothing here is persisted. */
public record ParkingChargePreviewResponse(
    LocalDate billingMonth,
    List<Row> items,
    long vehicleCount,
    long totalAmountDue,
    List<BillingPreviewWarning> warnings) {
  /** {@code ownerPersonId} is omitted when the apartment had no owner on the first day. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Row(
      UUID apartmentId,
      String apartmentCode,
      UUID ownerPersonId,
      UUID vehicleId,
      UUID vehicleRegistrationId,
      String plateNumber,
      VehicleType vehicleType,
      ParkingFeeCode feeCode,
      long rateVndPerVehicle,
      long amountDue) {}
}
