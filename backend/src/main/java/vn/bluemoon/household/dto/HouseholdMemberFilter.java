package vn.bluemoon.household.dto;

import java.util.UUID;

public record HouseholdMemberFilter(
    String status,
    UUID personId,
    java.time.LocalDate dateFrom,
    java.time.LocalDate dateTo
) {}