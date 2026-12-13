package vn.bluemoon.household.dto;

import java.util.List;
import vn.bluemoon.common.dto.PageMetadata;

public record HouseholdMemberListResponse(
    List<HouseholdMemberResponse> items,
    PageMetadata page
) {}