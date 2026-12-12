package vn.bluemoon.household.dto;

import java.util.List;

/** Flat pagination metadata, as specified by the C2 contract. */
public record HouseholdListResponse(List<HouseholdResponse> items, int page, int size, long totalElements,
    long totalPages) {}
