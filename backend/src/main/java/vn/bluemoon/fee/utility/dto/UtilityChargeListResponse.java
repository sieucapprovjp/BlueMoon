package vn.bluemoon.fee.utility.dto;

import java.util.List;

public record UtilityChargeListResponse(
    List<UtilityChargeResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
