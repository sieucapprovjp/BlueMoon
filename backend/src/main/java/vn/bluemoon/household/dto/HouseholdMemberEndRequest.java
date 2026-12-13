package vn.bluemoon.household.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class HouseholdMemberEndRequest extends StrictHouseholdRequest {
  @JsonDeserialize(using = HouseholdDateDeserializer.class)
  @NotNull public LocalDate endDate;
}
