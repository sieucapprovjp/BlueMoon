package vn.bluemoon.fee.utility.dto;

import java.util.List;

public record UtilityNoticeListResponse(
    List<UtilityNoticeResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
