package vn.bluemoon.fee.statistics.dto;

import java.util.List;

public record UtilityChargeStatisticsResponse(
    List<UtilityChargeStatisticsRow> items, FamilyStatisticsTotals totals) {}
