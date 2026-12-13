package vn.bluemoon.household.dto;

import jakarta.validation.constraints.NotBlank;

public record HouseholdCloseRequest(@NotBlank String closeReason) {
  public HouseholdCloseRequest {
    if (closeReason != null) closeReason = closeReason.trim();
  }
}