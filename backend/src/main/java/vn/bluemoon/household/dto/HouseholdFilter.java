package vn.bluemoon.household.dto;

import java.util.UUID;

public record HouseholdFilter(
    String q,
    String status,
    UUID apartmentId,
    UUID headPersonId,
    UUID memberPersonId
) {}