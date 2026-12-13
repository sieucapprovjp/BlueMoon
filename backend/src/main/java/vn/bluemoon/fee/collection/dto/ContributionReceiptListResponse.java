package vn.bluemoon.fee.collection.dto;

import java.util.List;

public record ContributionReceiptListResponse(
    List<ContributionReceiptResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
