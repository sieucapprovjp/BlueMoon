package vn.bluemoon.apartment.dto;

import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.UUID;

public record ApartmentOccupancyRequest(
    @NotNull UUID householdId,
    @NotNull @Pattern(regexp = "OWNER_OCCUPIED|TENANT") String occupancyType,
    @NotNull @JsonDeserialize(using = ApartmentDateDeserializer.class) LocalDate startDate
) {}
