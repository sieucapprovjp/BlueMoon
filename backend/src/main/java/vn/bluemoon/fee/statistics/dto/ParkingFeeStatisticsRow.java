package vn.bluemoon.fee.statistics.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import vn.bluemoon.fee.parking.ParkingFeeCode;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record ParkingFeeStatisticsRow(
    LocalDate serviceMonth,
    ParkingFeeCode feeCode,
    long chargeCount,
    long amountDue,
    long netCollected,
    long outstanding,
    BigDecimal collectionRate) {}
