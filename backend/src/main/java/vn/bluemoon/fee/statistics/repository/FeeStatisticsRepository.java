package vn.bluemoon.fee.statistics.repository;

import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.fee.rate.FeeCode;

/** Aggregates straight from the transactional tables; there is no summary table (FR-STAT-002). */
@Repository
public class FeeStatisticsRepository {
  private static final String ZONE = "Asia/Ho_Chi_Minh";

  private final NamedParameterJdbcTemplate named;

  public FeeStatisticsRepository(NamedParameterJdbcTemplate named) {
    this.named = named;
  }

  public record MandatoryRow(LocalDate billingMonth, FeeCode feeCode, long chargeCount,
      long amountDue, long netCollected) {}

  public record ContributionRow(UUID campaignId, String name, String status, Long targetAmount,
      long receiptCount, long netAmount) {}

  /** ACTIVE charges per month and fee type with allocations of receipts that have no reversal. */
  public List<MandatoryRow> mandatory(LocalDate monthFrom, LocalDate monthTo, FeeCode feeCode) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    StringBuilder where = new StringBuilder(" WHERE m.lifecycle_status = 'ACTIVE'");
    if (monthFrom != null) {
      where.append(" AND c.billing_month >= :from");
      params.addValue("from", monthFrom, Types.DATE);
    }
    if (monthTo != null) {
      where.append(" AND c.billing_month <= :to");
      params.addValue("to", monthTo, Types.DATE);
    }
    if (feeCode != null) {
      where.append(" AND m.fee_code = :code");
      params.addValue("code", feeCode.name());
    }
    return named.query("""
        SELECT c.billing_month, m.fee_code, count(*) AS charge_count,
               sum(m.amount_due) AS amount_due, COALESCE(sum(p.paid), 0) AS net_collected
        FROM mandatory_charge m
        JOIN billing_cycle c ON c.id = m.billing_cycle_id
        LEFT JOIN LATERAL (
          SELECT sum(pa.amount) AS paid
          FROM payment_allocation pa
          WHERE pa.mandatory_charge_id = m.id
            AND NOT EXISTS (
              SELECT 1 FROM payment_receipt_reversal rev
              WHERE rev.payment_receipt_id = pa.payment_receipt_id)
        ) p ON TRUE
        """ + where + """
         GROUP BY c.billing_month, m.fee_code
         ORDER BY c.billing_month ASC, m.fee_code ASC
        """, params, (rs, row) -> new MandatoryRow(
            rs.getObject("billing_month", LocalDate.class),
            FeeCode.valueOf(rs.getString("fee_code")), rs.getLong("charge_count"),
            rs.getLong("amount_due"), rs.getLong("net_collected")));
  }

  /**
   * Every ACTIVE or CLOSED campaign (and any other campaign that has a counted receipt) with the
   * net total of its non-reversed receipts whose business paid date lies in the range.
   */
  public List<ContributionRow> contributions(LocalDate paidFrom, LocalDate paidTo, UUID campaignId) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    StringBuilder join = new StringBuilder("""
        LEFT JOIN contribution_receipt r ON r.contribution_campaign_id = k.id
          AND NOT EXISTS (
            SELECT 1 FROM contribution_receipt_reversal rev
            WHERE rev.contribution_receipt_id = r.id)
        """);
    if (paidFrom != null) {
      join.append(" AND r.paid_at >= (CAST(:paidFrom AS date)::timestamp AT TIME ZONE '")
          .append(ZONE).append("')");
      params.addValue("paidFrom", paidFrom, Types.DATE);
    }
    if (paidTo != null) {
      join.append(" AND r.paid_at < ((CAST(:paidTo AS date) + 1)::timestamp AT TIME ZONE '")
          .append(ZONE).append("')");
      params.addValue("paidTo", paidTo, Types.DATE);
    }
    String where = " WHERE TRUE";
    String having = " HAVING k.status IN ('ACTIVE', 'CLOSED') OR count(r.id) > 0";
    if (campaignId != null) {
      where = " WHERE k.id = :campaignId";
      having = "";
      params.addValue("campaignId", campaignId);
    }
    return named.query("""
        SELECT k.id, k.name, k.status, k.target_amount, count(r.id) AS receipt_count,
               COALESCE(sum(r.amount), 0) AS net_amount
        FROM contribution_campaign k
        """ + join + where + """
         GROUP BY k.id, k.name, k.status, k.target_amount, k.start_date
        """ + having + """
         ORDER BY k.start_date DESC, k.name ASC, k.id ASC
        """, params, (rs, row) -> new ContributionRow(rs.getObject("id", UUID.class),
            rs.getString("name"), rs.getString("status"),
            rs.getObject("target_amount", Long.class), rs.getLong("receipt_count"),
            rs.getLong("net_amount")));
  }
}
