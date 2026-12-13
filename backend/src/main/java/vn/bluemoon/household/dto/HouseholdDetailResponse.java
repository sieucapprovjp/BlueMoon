package vn.bluemoon.household.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** HouseholdResponse plus the memberships covering the current business date. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record HouseholdDetailResponse(UUID id, String status, HouseholdHeadSummary currentHead,
    HouseholdOccupancySummary currentOccupancy, int activeMemberCount, Instant closedAt, String closeReason,
    Instant createdAt, Instant updatedAt, List<HouseholdMemberResponse> members) {

  public static HouseholdDetailResponse of(HouseholdResponse h, List<HouseholdMemberResponse> members) {
    return new HouseholdDetailResponse(h.id(), h.status(), h.currentHead(), h.currentOccupancy(),
        h.activeMemberCount(), h.closedAt(), h.closeReason(), h.createdAt(), h.updatedAt(), members);
  }
}
