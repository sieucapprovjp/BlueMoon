package vn.bluemoon.household.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record HouseholdCreateRequest(
    @NotNull UUID headPersonId,
    @NotNull LocalDate startDate,
    List<UUID> memberPersonIds
) {
  public HouseholdCreateRequest {
    if (memberPersonIds == null) memberPersonIds = List.of();
  }
}