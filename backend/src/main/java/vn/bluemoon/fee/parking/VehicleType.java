package vn.bluemoon.fee.parking;

public enum VehicleType {
  MOTORCYCLE(ParkingFeeCode.MOTORCYCLE_PARKING),
  CAR(ParkingFeeCode.CAR_PARKING);

  private final ParkingFeeCode feeCode;

  VehicleType(ParkingFeeCode feeCode) {
    this.feeCode = feeCode;
  }

  /** The per-vehicle parking fee a vehicle of this type is charged. */
  public ParkingFeeCode feeCode() {
    return feeCode;
  }
}
