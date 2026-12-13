package vn.bluemoon.household.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record HouseholdMemberAddRequest(
    @NotNull UUID personId,
    @NotNull LocalDate startDate,
    Boolean endPriorMembership
) {
  public HouseholdMemberAddRequest {
    if (endPriorMembership == null) endPriorMembership = false;
  }
}