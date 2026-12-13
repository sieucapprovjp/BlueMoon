package vn.bluemoon.fee.billing.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.common.security.CurrentActor;
import vn.bluemoon.fee.billing.dto.BillingCycleResponse;
import vn.bluemoon.fee.billing.dto.BillingRateSnapshot;
import vn.bluemoon.fee.rate.FeeCode;

@Repository
public class BillingCycleRepository {
  private static final String COLUMNS = """
      c.id, c.billing_month, c.due_date, c.confirmed_at,
      (SELECT count(*) FROM mandatory_charge m
        WHERE m.billing_cycle_id = c.id AND m.lifecycle_status = 'ACTIVE') AS charge_count,
      (SELECT COALESCE(sum(m.amount_due), 0) FROM mandatory_charge m
        WHERE m.billing_cycle_id = c.id AND m.lifecycle_status = 'ACTIVE') AS total_amount_due
      """;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "billingMonth", "c.billing_month",
      "dueDate", "c.due_date",
      "confirmedAt", "c.confirmed_at");

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public BillingCycleRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<BillingCycleResponse> findAll(LocalDate monthFrom, LocalDate monthTo, Sort sort,
      int limit, long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit)
        .addValue("offset", offset);
    String where = where(monthFrom, monthTo, params);
    return named.query("SELECT " + COLUMNS + " FROM billing_cycle c" + where
        + " ORDER BY " + orderBy(sort) + " LIMIT :limit OFFSET :offset", params, this::map);
  }

  public long count(LocalDate monthFrom, LocalDate monthTo) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(monthFrom, monthTo, params);
    Long count = named.queryForObject(
        "SELECT count(*) FROM billing_cycle c" + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<BillingCycleResponse> findById(UUID id) {
    return jdbc.query("SELECT " + COLUMNS + " FROM billing_cycle c WHERE c.id = ?",
        this::map, id).stream().findFirst();
  }

  public Optional<BillingCycleResponse> findByMonth(LocalDate month) {
    return jdbc.query("SELECT " + COLUMNS + " FROM billing_cycle c WHERE c.billing_month = ?",
        this::map, month).stream().findFirst();
  }

  /** Returns empty when the month was confirmed concurrently, so the caller can re-read it. */
  public Optional<UUID> insertIfAbsent(LocalDate month, LocalDate dueDate) {
    return jdbc.query("""
        INSERT INTO billing_cycle (billing_month, due_date, confirmed_by)
        VALUES (?, ?, ?)
        ON CONFLICT (billing_month) DO NOTHING
        RETURNING id
        """, (rs, row) -> rs.getObject("id", UUID.class), month, dueDate,
        CurrentActor.accountIdOrNull())
        .stream().findFirst();
  }

  public Optional<BillingRateSnapshot> effectiveRate(FeeCode feeCode, LocalDate month) {
    return jdbc.query("""
        SELECT id, fee_code, rate_vnd_per_square_meter,
          lower(valid_months) AS effective_from
        FROM fee_rate
        WHERE fee_code = ? AND valid_months @> CAST(? AS date)
        ORDER BY lower(valid_months) DESC
        LIMIT 1
        """, (rs, row) -> new BillingRateSnapshot(
            FeeCode.valueOf(rs.getString("fee_code")),
            rs.getObject("id", UUID.class),
            rs.getLong("rate_vnd_per_square_meter"),
            rs.getObject("effective_from", LocalDate.class)), feeCode.name(), month)
        .stream().findFirst();
  }

  private String where(LocalDate monthFrom, LocalDate monthTo, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (monthFrom != null) {
      where.append(" AND c.billing_month >= :monthFrom");
      params.addValue("monthFrom", monthFrom, Types.DATE);
    }
    if (monthTo != null) {
      where.append(" AND c.billing_month <= :monthTo");
      params.addValue("monthTo", monthTo, Types.DATE);
    }
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "c.billing_month DESC, c.id ASC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", c.id ASC").toString();
  }

  private BillingCycleResponse map(ResultSet rs, int row) throws SQLException {
    return new BillingCycleResponse(
        rs.getObject("id", UUID.class),
        rs.getObject("billing_month", LocalDate.class),
        rs.getObject("due_date", LocalDate.class),
        rs.getObject("confirmed_at", OffsetDateTime.class).toInstant(),
        rs.getLong("charge_count"),
        rs.getLong("total_amount_due"));
  }
}
