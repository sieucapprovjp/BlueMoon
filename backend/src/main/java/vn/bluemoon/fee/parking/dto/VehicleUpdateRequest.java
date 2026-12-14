package vn.bluemoon.fee.parking.dto;

import jakarta.validation.constraints.Size;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class VehicleUpdateRequest extends StrictFeeRequest {
  @Size(max = 32)
  private String plateNumber;

  private String vehicleType;

  @Size(max = 255)
  private String description;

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

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }
}
