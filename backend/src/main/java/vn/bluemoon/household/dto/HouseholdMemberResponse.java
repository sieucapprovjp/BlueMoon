package vn.bluemoon.household.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record HouseholdMemberResponse(UUID id, UUID householdId, UUID personId, String fullName,
    String nationalId, @JsonProperty("isCurrentHead") boolean isCurrentHead, LocalDate startDate,
    LocalDate endDate, Instant createdAt) {}
