package vn.bluemoon.household.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record HouseholdMemberEndRequest(@NotNull LocalDate endDate) {}