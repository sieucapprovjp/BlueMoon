package vn.bluemoon.household.dto;

import java.util.List;

public record HouseholdMemberListResponse(List<HouseholdMemberResponse> items, int page, int size,
    long totalElements, long totalPages) {}
