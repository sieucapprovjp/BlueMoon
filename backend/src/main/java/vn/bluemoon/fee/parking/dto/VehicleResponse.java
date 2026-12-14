package vn.bluemoon.fee.parking.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.bluemoon.fee.parking.VehicleType;

/** A vehicle with its registration history, newest first. */
public record VehicleResponse(
    UUID id,
    String plateNumber,
    VehicleType vehicleType,
    List<VehicleRegistrationResponse> registrations,
    Instant createdAt,
    Instant updatedAt) {}
