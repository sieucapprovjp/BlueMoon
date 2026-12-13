package vn.bluemoon.household.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ClosedHouseholdMemberResponse(
    UUID id,
    UUID householdId,
    UUID personId,
    String fullName,
    LocalDate startDate,
    LocalDate endDate,
    Instant createdAt
) {}