package vn.bluemoon.fee.parking.dto;

import java.util.List;

public record VehicleListResponse(
    List<VehicleResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
