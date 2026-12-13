package vn.bluemoon.apartment.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

/** Starts the very first ownership period of an apartment that has never had an owner. */
public record ApartmentInitialOwnerRequest(
    @NotNull UUID ownerId,
    @NotNull @JsonDeserialize(using = ApartmentDateDeserializer.class) LocalDate startDate,
    String changeNote
) {}
