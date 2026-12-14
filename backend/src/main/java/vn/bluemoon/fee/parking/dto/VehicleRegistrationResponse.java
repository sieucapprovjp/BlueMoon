package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.parking.VehicleStatus;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record VehicleRegistrationResponse(
    UUID id,
    UUID householdId,
    UUID apartmentId,
    String apartmentCode,
    LocalDate startDate,
    LocalDate effectiveTo,
    VehicleStatus status) {}
