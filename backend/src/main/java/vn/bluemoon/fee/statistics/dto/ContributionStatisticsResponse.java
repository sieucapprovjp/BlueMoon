package vn.bluemoon.fee.statistics.dto;

import java.util.List;

public record ContributionStatisticsResponse(
    List<ContributionStatisticsRow> items, long totalNetAmount, long totalReceiptCount) {}
