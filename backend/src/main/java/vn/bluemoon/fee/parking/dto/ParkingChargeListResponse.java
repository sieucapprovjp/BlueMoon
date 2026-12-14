package vn.bluemoon.fee.parking.dto;

import java.util.List;

public record ParkingChargeListResponse(
    List<ParkingChargeResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
