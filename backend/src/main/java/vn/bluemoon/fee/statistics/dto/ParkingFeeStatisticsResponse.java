package vn.bluemoon.fee.statistics.dto;

import java.util.List;

public record ParkingFeeStatisticsResponse(
    List<ParkingFeeStatisticsRow> items, FamilyStatisticsTotals totals) {}
