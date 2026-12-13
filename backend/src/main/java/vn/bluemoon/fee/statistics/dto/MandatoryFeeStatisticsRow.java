package vn.bluemoon.fee.statistics.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import vn.bluemoon.fee.rate.FeeCode;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record MandatoryFeeStatisticsRow(
    LocalDate billingMonth,
    FeeCode feeCode,
    long chargeCount,
    long amountDue,
    long netCollected,
    long outstanding,
    BigDecimal collectionRate) {}
