package vn.bluemoon.household.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record HouseholdResponse(UUID id, String status, HouseholdHeadSummary currentHead,
    HouseholdOccupancySummary currentOccupancy, int activeMemberCount, Instant closedAt, String closeReason,
    Instant createdAt, Instant updatedAt) {}
