package vn.bluemoon.household.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class HouseholdCreateRequest extends StrictHouseholdRequest {
  @NotNull public UUID headPersonId;
  @JsonDeserialize(using = HouseholdDateDeserializer.class)
  @NotNull public LocalDate startDate;
  public List<@NotNull UUID> memberPersonIds;
}
