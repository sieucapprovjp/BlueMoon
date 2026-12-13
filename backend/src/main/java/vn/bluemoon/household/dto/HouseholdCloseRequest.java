package vn.bluemoon.household.dto;

import jakarta.validation.constraints.NotBlank;

public class HouseholdCloseRequest extends StrictHouseholdRequest {
  @NotBlank public String closeReason;
}
