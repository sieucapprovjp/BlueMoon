package vn.bluemoon.fee.statistics.repository;

import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.utility.UtilityType;

/** v2.0 collection figures for parking and utility charges, computed on demand (FR-V2-010). */
@Repository
public class FamilyStatisticsRepository {
  public record ParkingRow(LocalDate billingMonth, ParkingFeeCode feeCode, long chargeCount,
      long amountDue, long netCollected) {}

  public record UtilityRow(LocalDate serviceMonth, UtilityType utilityType, long chargeCount,
      long amountDue, long netCollected) {}

  private final NamedParameterJdbcTemplate named;

  public FamilyStatisticsRepository(NamedParameterJdbcTemplate named) {
    this.named = named;
  }

  public List<ParkingRow> parking(LocalDate monthFrom, LocalDate monthTo, ParkingFeeCode code) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    StringBuilder where = new StringBuilder(" WHERE pc.lifecycle_status = 'ACTIVE'");
    range(where, params, "c.billing_month", monthFrom, monthTo);
    if (code != null) {
      where.append(" AND pc.fee_code = :code");
      params.addValue("code", code.name());
    }
    return named.query("""
        SELECT c.billing_month, pc.fee_code, count(*) AS charge_count,
               sum(pc.amount_due) AS amount_due, COALESCE(sum(p.paid), 0) AS net_collected
        FROM parking_charge pc
        JOIN billing_cycle c ON c.id = pc.billing_cycle_id
        LEFT JOIN LATERAL (
          SELECT sum(pa.amount) AS paid
          FROM payment_allocation pa
          WHERE pa.parking_charge_id = pc.id
            AND NOT EXISTS (
              SELECT 1 FROM payment_receipt_reversal rev
              WHERE rev.payment_receipt_id = pa.payment_receipt_id)
        ) p ON TRUE
        """ + where + """
         GROUP BY c.billing_month, pc.fee_code
         ORDER BY c.billing_month ASC, pc.fee_code ASC
        """, params, (rs, row) -> new ParkingRow(rs.getObject("billing_month", LocalDate.class),
        ParkingFeeCode.valueOf(rs.getString("fee_code")), rs.getLong("charge_count"),
        rs.getLong("amount_due"), rs.getLong("net_collected")));
  }

  public List<UtilityRow> utility(LocalDate monthFrom, LocalDate monthTo, UtilityType type) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    StringBuilder where = new StringBuilder(" WHERE uc.lifecycle_status = 'ACTIVE'");
    range(where, params, "n.service_month", monthFrom, monthTo);
    if (type != null) {
      where.append(" AND n.utility_type = :type");
      params.addValue("type", type.name());
    }
    return named.query("""
        SELECT n.service_month, n.utility_type, count(*) AS charge_count,
               sum(uc.amount_due) AS amount_due, COALESCE(sum(p.paid), 0) AS net_collected
        FROM utility_charge uc
        JOIN utility_notice n ON n.id = uc.utility_notice_id
        LEFT JOIN LATERAL (
          SELECT sum(pa.amount) AS paid
          FROM payment_allocation pa
          WHERE pa.utility_charge_id = uc.id
            AND NOT EXISTS (
              SELECT 1 FROM payment_receipt_reversal rev
              WHERE rev.payment_receipt_id = pa.payment_receipt_id)
        ) p ON TRUE
        """ + where + """
         GROUP BY n.service_month, n.utility_type
         ORDER BY n.service_month ASC, n.utility_type ASC
        """, params, (rs, row) -> new UtilityRow(rs.getObject("service_month", LocalDate.class),
        UtilityType.valueOf(rs.getString("utility_type")), rs.getLong("charge_count"),
        rs.getLong("amount_due"), rs.getLong("net_collected")));
  }

  private static void range(StringBuilder where, MapSqlParameterSource params, String column,
      LocalDate from, LocalDate to) {
    if (from != null) {
      where.append(" AND ").append(column).append(" >= :from");
      params.addValue("from", from, Types.DATE);
    }
    if (to != null) {
      where.append(" AND ").append(column).append(" <= :to");
      params.addValue("to", to, Types.DATE);
    }
  }
}
