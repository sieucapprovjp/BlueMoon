package vn.bluemoon.household.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record HouseholdHeadTermResponse(UUID id, UUID householdId, UUID personId, String fullName,
    LocalDate startDate, LocalDate endDate, Instant createdAt) {}
