package vn.bluemoon.fee.parking.dto;

import java.util.List;

public record VehicleFeeRateListResponse(
    List<VehicleFeeRateResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
