package vn.bluemoon.fee.parking.dto;

import jakarta.validation.constraints.Size;
import vn.bluemoon.fee.common.StrictFeeRequest;

/** Partial update; at least one field is required (checked by the service). */
public class VehicleUpdateRequest extends StrictFeeRequest {
  @Size(max = 64)
  private String plateNumber;

  private String vehicleType;

  public String getPlateNumber() {
    return plateNumber;
  }

  public void setPlateNumber(String plateNumber) {
    this.plateNumber = plateNumber;
  }

  public String getVehicleType() {
    return vehicleType;
  }

  public void setVehicleType(String vehicleType) {
    this.vehicleType = vehicleType;
  }
}
