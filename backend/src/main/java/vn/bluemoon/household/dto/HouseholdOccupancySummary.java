package vn.bluemoon.household.dto;

import java.time.LocalDate;
import java.util.UUID;

public record HouseholdOccupancySummary(UUID occupancyId, UUID apartmentId, String apartmentCode,
    String occupancyType, LocalDate startDate) {}
