package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.bluemoon.fee.parking.VehicleStatus;
import vn.bluemoon.fee.parking.VehicleType;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VehicleDetailResponse(
    UUID id,
    String plateNumber,
    VehicleType vehicleType,
    String description,
    VehicleStatus status,
    VehicleRegistrationResponse registration,
    Instant createdAt,
    Instant updatedAt,
    List<VehicleRegistrationResponse> registrations) {

  public static VehicleDetailResponse of(VehicleResponse vehicle,
      List<VehicleRegistrationResponse> registrations) {
    return new VehicleDetailResponse(vehicle.id(), vehicle.plateNumber(), vehicle.vehicleType(),
        vehicle.description(), vehicle.status(), vehicle.registration(), vehicle.createdAt(),
        vehicle.updatedAt(), registrations);
  }
}
