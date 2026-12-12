package vn.bluemoon.fee.campaign.dto;

import java.util.List;

public record CampaignListResponse(
    List<CampaignResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
