package vn.bluemoon.fee.campaign.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.campaign.CampaignStatus;

public record CampaignResponse(
    UUID id,
    String name,
    String description,
    LocalDate startDate,
    LocalDate endDate,
    Long targetAmount,
    Long suggestedAmount,
    CampaignStatus status,
    Instant createdAt,
    Instant updatedAt) {}
