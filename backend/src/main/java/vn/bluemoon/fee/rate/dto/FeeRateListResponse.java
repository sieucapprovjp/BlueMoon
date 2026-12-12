package vn.bluemoon.fee.rate.dto;

import java.util.List;

public record FeeRateListResponse(
    List<FeeRateResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
