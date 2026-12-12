package vn.bluemoon.household.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public class HouseholdHeadTransferRequest extends StrictHouseholdRequest {
  @NotNull public UUID newHeadPersonId;
  @JsonDeserialize(using = HouseholdDateDeserializer.class)
  @NotNull public LocalDate effectiveDate;
}
