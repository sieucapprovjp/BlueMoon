package vn.bluemoon.fee.statistics.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.rate.FeeCode;
import vn.bluemoon.fee.statistics.dto.ContributionStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.ContributionStatisticsRow;
import vn.bluemoon.fee.statistics.dto.MandatoryFeeStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.MandatoryFeeStatisticsRow;
import vn.bluemoon.fee.statistics.dto.MandatoryFeeStatisticsTotals;
import vn.bluemoon.fee.statistics.repository.FeeStatisticsRepository;

/** E4: collection statistics computed on demand from transactional records (FR-STAT-001/002). */
@Service
public class FeeStatisticsService {
  private static final int RATE_SCALE = 4;

  private final FeeStatisticsRepository repository;

  public FeeStatisticsService(FeeStatisticsRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public MandatoryFeeStatisticsResponse mandatoryFees(LocalDate monthFrom, LocalDate monthTo,
      String feeCode) {
    requireFirstOfMonth("monthFrom", monthFrom);
    requireFirstOfMonth("monthTo", monthTo);
    if (monthFrom != null && monthTo != null && monthFrom.isAfter(monthTo)) {
      throw FeeException.validation("monthFrom", "monthFrom must be on or before monthTo.");
    }
    FeeCode code = parseFeeCode(feeCode);
    List<MandatoryFeeStatisticsRow> rows = repository.mandatory(monthFrom, monthTo, code).stream()
        .map(row -> {
          long outstanding = Math.max(0, row.amountDue() - row.netCollected());
          return new MandatoryFeeStatisticsRow(row.billingMonth(), row.feeCode(),
              row.chargeCount(), row.amountDue(), row.netCollected(), outstanding,
              rate(row.netCollected(), row.amountDue()));
        }).toList();
    long due = rows.stream().mapToLong(MandatoryFeeStatisticsRow::amountDue).sum();
    long collected = rows.stream().mapToLong(MandatoryFeeStatisticsRow::netCollected).sum();
    return new MandatoryFeeStatisticsResponse(rows, new MandatoryFeeStatisticsTotals(
        due, collected, Math.max(0, due - collected), rate(collected, due)));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ContributionStatisticsResponse contributions(LocalDate paidFrom, LocalDate paidTo,
      UUID campaignId) {
    if (paidFrom != null && paidTo != null && paidFrom.isAfter(paidTo)) {
      throw FeeException.validation("paidFrom", "paidFrom must be on or before paidTo.");
    }
    List<ContributionStatisticsRow> rows = repository.contributions(paidFrom, paidTo, campaignId)
        .stream().map(row -> new ContributionStatisticsRow(row.campaignId(), row.name(),
            row.status(), row.targetAmount(), row.receiptCount(), row.netAmount())).toList();
    return new ContributionStatisticsResponse(rows,
        rows.stream().mapToLong(ContributionStatisticsRow::netAmount).sum(),
        rows.stream().mapToLong(ContributionStatisticsRow::receiptCount).sum());
  }

  static BigDecimal rate(long collected, long due) {
    if (due <= 0) return null;
    return BigDecimal.valueOf(collected).divide(BigDecimal.valueOf(due), RATE_SCALE,
        RoundingMode.HALF_UP);
  }

  private static void requireFirstOfMonth(String field, LocalDate value) {
    if (value != null && value.getDayOfMonth() != 1) {
      throw FeeException.validation(field, "The date must be the first day of a month.");
    }
  }

  private static FeeCode parseFeeCode(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return FeeCode.valueOf(raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation("feeCode", "Unsupported fee code: " + raw);
    }
  }
}
