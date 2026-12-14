package vn.bluemoon.fee.statistics.service;

import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.statistics.dto.FamilyStatisticsTotals;
import vn.bluemoon.fee.statistics.dto.ParkingFeeStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.ParkingFeeStatisticsRow;
import vn.bluemoon.fee.statistics.dto.UtilityChargeStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.UtilityChargeStatisticsRow;
import vn.bluemoon.fee.statistics.repository.FamilyStatisticsRepository;
import vn.bluemoon.fee.utility.UtilityType;

/** FR-V2-010: parking and utility collection statistics, computed on demand. */
@Service
public class FamilyStatisticsService {
  private final FamilyStatisticsRepository repository;

  public FamilyStatisticsService(FamilyStatisticsRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ParkingFeeStatisticsResponse parking(LocalDate monthFrom, LocalDate monthTo, String feeCode) {
    checkRange(monthFrom, monthTo);
    ParkingFeeCode code = FeeListRules.parseOptional(ParkingFeeCode.class, "feeCode", feeCode);
    List<ParkingFeeStatisticsRow> rows = repository.parking(monthFrom, monthTo, code).stream()
        .map(row -> new ParkingFeeStatisticsRow(row.billingMonth(), row.feeCode(), row.chargeCount(),
            row.amountDue(), row.netCollected(), Math.max(0, row.amountDue() - row.netCollected()),
            FeeStatisticsService.rate(row.netCollected(), row.amountDue()))).toList();
    return new ParkingFeeStatisticsResponse(rows, totals(
        rows.stream().mapToLong(ParkingFeeStatisticsRow::amountDue).sum(),
        rows.stream().mapToLong(ParkingFeeStatisticsRow::netCollected).sum()));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public UtilityChargeStatisticsResponse utility(LocalDate monthFrom, LocalDate monthTo,
      String utilityType) {
    checkRange(monthFrom, monthTo);
    UtilityType type = FeeListRules.parseOptional(UtilityType.class, "utilityType", utilityType);
    List<UtilityChargeStatisticsRow> rows = repository.utility(monthFrom, monthTo, type).stream()
        .map(row -> new UtilityChargeStatisticsRow(row.serviceMonth(), row.utilityType(),
            row.chargeCount(), row.amountDue(), row.netCollected(),
            Math.max(0, row.amountDue() - row.netCollected()),
            FeeStatisticsService.rate(row.netCollected(), row.amountDue()))).toList();
    return new UtilityChargeStatisticsResponse(rows, totals(
        rows.stream().mapToLong(UtilityChargeStatisticsRow::amountDue).sum(),
        rows.stream().mapToLong(UtilityChargeStatisticsRow::netCollected).sum()));
  }

  private static FamilyStatisticsTotals totals(long due, long collected) {
    return new FamilyStatisticsTotals(due, collected, Math.max(0, due - collected),
        FeeStatisticsService.rate(collected, due));
  }

  private static void checkRange(LocalDate from, LocalDate to) {
    FeeListRules.optionalMonth("monthFrom", from);
    FeeListRules.optionalMonth("monthTo", to);
    if (from != null && to != null && from.isAfter(to)) {
      throw FeeException.validation("monthFrom", "monthFrom must be on or before monthTo.");
    }
  }
}
