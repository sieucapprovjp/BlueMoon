package vn.bluemoon.fee.collection.repository;

import java.sql.Types;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

/** SQL fragments shared by the two receipt repositories. {@code r} is the receipt, {@code rev} its reversal. */
final class ReceiptSql {
  static final String ZONE = "Asia/Ho_Chi_Minh";

  private ReceiptSql() {}

  /** Appends the filters that exist on both receipt tables. */
  static void commonFilters(StringBuilder where, ReceiptFilter filter, MapSqlParameterSource params) {
    if (filter.receiptNumber() != null) {
      where.append(" AND position(lower(:number) in lower(r.receipt_number)) > 0");
      params.addValue("number", filter.receiptNumber());
    }
    if (filter.paymentMethod() != null) {
      where.append(" AND r.payment_method = :method");
      params.addValue("method", filter.paymentMethod().name());
    }
    if (filter.status() != null) {
      where.append(filter.status() == vn.bluemoon.fee.collection.ReceiptStatus.REVERSED
          ? " AND rev.id IS NOT NULL" : " AND rev.id IS NULL");
    }
    if (filter.paidFrom() != null) {
      where.append(" AND r.paid_at >= (CAST(:paidFrom AS date)::timestamp AT TIME ZONE '")
          .append(ZONE).append("')");
      params.addValue("paidFrom", filter.paidFrom(), Types.DATE);
    }
    if (filter.paidTo() != null) {
      where.append(" AND r.paid_at < ((CAST(:paidTo AS date) + 1)::timestamp AT TIME ZONE '")
          .append(ZONE).append("')");
      params.addValue("paidTo", filter.paidTo(), Types.DATE);
    }
  }
}
