package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.fee.parking.VehicleStatus;
import vn.bluemoon.fee.parking.VehicleType;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VehicleResponse(
    UUID id,
    String plateNumber,
    VehicleType vehicleType,
    String description,
    VehicleStatus status,
    VehicleRegistrationResponse registration,
    Instant createdAt,
    Instant updatedAt) {}
