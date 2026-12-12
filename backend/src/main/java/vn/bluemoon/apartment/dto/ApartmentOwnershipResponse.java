package vn.bluemoon.apartment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApartmentOwnershipResponse(
    UUID id, UUID apartmentId, UUID ownerId, LocalDate startDate, LocalDate endDate
) {}
