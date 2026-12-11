package vn.bluemoon.apartment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApartmentOccupancyResponse(
    UUID id, UUID apartmentId, UUID householdId, String occupancyType,
    LocalDate startDate, LocalDate endDate
) {}
