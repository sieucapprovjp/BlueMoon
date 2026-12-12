package vn.bluemoon.fee.billing.dto;

import java.util.List;

public record MandatoryChargeListResponse(
    List<MandatoryChargeResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
