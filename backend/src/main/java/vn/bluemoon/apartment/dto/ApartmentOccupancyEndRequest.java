package vn.bluemoon.apartment.dto;

import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.LocalDate;

public record ApartmentOccupancyEndRequest(@NotNull @JsonDeserialize(using = ApartmentDateDeserializer.class) LocalDate endDate) {}
