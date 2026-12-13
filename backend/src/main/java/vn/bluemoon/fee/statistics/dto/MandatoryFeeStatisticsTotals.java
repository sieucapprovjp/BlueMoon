package vn.bluemoon.fee.statistics.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record MandatoryFeeStatisticsTotals(
    long amountDue, long netCollected, long outstanding, BigDecimal collectionRate) {}
