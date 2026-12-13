package vn.bluemoon.household.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.bluemoon.household.entity.Household;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record HouseholdDetailResponse(
    UUID id,
    String status,
    HeadSummary currentHead,
    OccupancySummary currentOccupancy,
    long activeMemberCount,
    List<HouseholdMemberResponse> currentMembers,
    Instant createdAt,
    Instant updatedAt,
    Instant closedAt,
    String closeReason
) {
  public record HeadSummary(UUID termId, UUID personId, String fullName, LocalDate startDate) {}
  public record OccupancySummary(UUID householdOccupancyId, UUID apartmentId, String apartmentCode,
                                 String occupancyType, LocalDate startDate) {}

  public static HouseholdDetailResponse from(Household h, HeadSummary head,
                                             OccupancySummary occupancy,
                                             long activeMemberCount,
                                             List<HouseholdMemberResponse> members) {
    return new HouseholdDetailResponse(
        h.getId(),
        h.isClosed() ? "CLOSED" : "ACTIVE",
        head, occupancy, activeMemberCount, members,
        h.getCreatedAt(), h.getUpdatedAt(), h.getClosedAt(), h.getCloseReason());
  }
}