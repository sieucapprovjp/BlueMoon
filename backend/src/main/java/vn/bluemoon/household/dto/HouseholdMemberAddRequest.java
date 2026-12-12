package vn.bluemoon.household.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public class HouseholdMemberAddRequest extends StrictHouseholdRequest {
  @NotNull public UUID personId;
  @JsonDeserialize(using = HouseholdDateDeserializer.class)
  @NotNull public LocalDate startDate;
  public Boolean endPriorMembership;
}
