package vn.bluemoon.temporaryrecord.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TemporaryRecordResponse(
    UUID id, UUID personId, UUID householdId, UUID apartmentId,
    LocalDate startDate, LocalDate expectedEndDate, LocalDate actualEndDate,
    String destination, String previousLocation, String reason, String status,
    Instant cancelledAt, Instant createdAt, Instant updatedAt) {}
