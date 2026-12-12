package vn.bluemoon.household.dto;

import java.time.LocalDate;
import java.util.UUID;

public record HouseholdHeadSummary(UUID termId, UUID personId, String fullName, LocalDate startDate) {}
