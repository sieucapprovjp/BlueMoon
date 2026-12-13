package vn.bluemoon.household.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record HouseholdHeadTransferRequest(
    @NotNull UUID newHeadPersonId,
    @NotNull LocalDate effectiveDate
) {}