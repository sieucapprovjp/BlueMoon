package vn.bluemoon.apartment.dto;

import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.LocalDate;
import java.util.UUID;

public record ApartmentOwnerTransferRequest(
    @NotNull UUID newOwnerId,
    @NotNull @JsonDeserialize(using = ApartmentDateDeserializer.class) LocalDate effectiveDate,
    String changeNote
) {}
