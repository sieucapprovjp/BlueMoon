package vn.bluemoon.fee.statistics.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContributionStatisticsRow(
    UUID campaignId,
    String campaignName,
    String campaignStatus,
    Long targetAmount,
    long receiptCount,
    long netAmount) {}
