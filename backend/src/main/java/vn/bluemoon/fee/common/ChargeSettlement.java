package vn.bluemoon.fee.common;

import java.sql.Types;
import java.time.LocalDate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;

/** Settlement state shared by the parking and utility charge families (same rules as mandatory charges). */
public final class ChargeSettlement {
  private ChargeSettlement() {}

  public static MandatoryChargePaymentStatus status(long amountDue, long paidAmount,
      LocalDate dueDate, LocalDate today) {
    if (paidAmount >= amountDue) return MandatoryChargePaymentStatus.PAID;
    // A charge without a due date (utility charges) is never overdue.
    if (dueDate != null && today.isAfter(dueDate)) return MandatoryChargePaymentStatus.OVERDUE;
    if (paidAmount > 0) return MandatoryChargePaymentStatus.PARTIALLY_PAID;
    return MandatoryChargePaymentStatus.UNPAID;
  }

  /**
   * Lateral join exposing {@code p.paid}: allocations against the charge from receipts that have
   * no reversal. {@code allocationColumn} is the {@code payment_allocation} foreign-key column.
   */
  public static String paidLateral(String chargeAlias, String allocationColumn) {
    return """
        LEFT JOIN LATERAL (
          SELECT COALESCE(sum(pa.amount), 0) AS paid
          FROM payment_allocation pa
          JOIN payment_receipt pr ON pr.id = pa.payment_receipt_id
          WHERE pa.%s = %s.id
            AND NOT EXISTS (
              SELECT 1 FROM payment_receipt_reversal r WHERE r.payment_receipt_id = pr.id)
        ) p ON TRUE
        """.formatted(allocationColumn, chargeAlias);
  }

  public static void appendFilter(StringBuilder where, MapSqlParameterSource params,
      MandatoryChargePaymentStatus status, LocalDate today, String amountColumn, String dueColumn) {
    if (status == null) return;
    params.addValue("today", today, Types.DATE);
    switch (status) {
      case PAID -> where.append(" AND p.paid >= ").append(amountColumn);
      case OVERDUE -> where.append(" AND p.paid < ").append(amountColumn)
          .append(" AND CAST(:today AS date) > ").append(dueColumn);
      case PARTIALLY_PAID -> where.append(" AND p.paid > 0 AND p.paid < ").append(amountColumn)
          .append(" AND CAST(:today AS date) <= ").append(dueColumn);
      case UNPAID -> where.append(" AND p.paid = 0 AND CAST(:today AS date) <= ").append(dueColumn);
    }
  }
}
