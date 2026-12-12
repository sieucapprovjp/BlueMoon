package vn.bluemoon.fee.billing.dto;

import java.util.List;

public record BillingCycleListResponse(
    List<BillingCycleResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
