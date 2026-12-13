package vn.bluemoon.fee.statistics.dto;

import java.util.List;

public record MandatoryFeeStatisticsResponse(
    List<MandatoryFeeStatisticsRow> items, MandatoryFeeStatisticsTotals totals) {}
