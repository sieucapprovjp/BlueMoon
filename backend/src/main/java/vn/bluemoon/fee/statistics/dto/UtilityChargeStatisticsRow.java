package vn.bluemoon.fee.statistics.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import vn.bluemoon.fee.utility.UtilityType;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record UtilityChargeStatisticsRow(
    LocalDate serviceMonth,
    UtilityType utilityType,
    long chargeCount,
    long amountDue,
    long netCollected,
    long outstanding,
    BigDecimal collectionRate) {}
