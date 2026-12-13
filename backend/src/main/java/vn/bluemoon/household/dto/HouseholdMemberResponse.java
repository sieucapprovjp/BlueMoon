package vn.bluemoon.household.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record HouseholdMemberResponse(
    UUID id,
    UUID householdId,
    UUID personId,
    String fullName,
    boolean isCurrentHead,
    LocalDate startDate,
    LocalDate endDate,
    Instant createdAt
) {}