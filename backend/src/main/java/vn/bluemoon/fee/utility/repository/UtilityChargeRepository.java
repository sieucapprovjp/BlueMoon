package vn.bluemoon.fee.utility.repository;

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
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.common.ChargeSettlement;
import vn.bluemoon.fee.utility.UtilityType;
import vn.bluemoon.fee.utility.dto.UtilityChargeResponse;

@Repository
public class UtilityChargeRepository {
  private static final String COLUMNS = """
      c.id, c.utility_notice_id, c.apartment_id, a.code AS apartment_code, c.owner_person_id,
      n.utility_type, n.service_month, n.provider, n.due_date, c.amount_due, c.lifecycle_status,
      c.voided_at, c.void_reason, c.created_at, p.paid AS paid_amount
      """;

  private static final String FROM = """
      FROM utility_charge c
      JOIN utility_notice n ON n.id = c.utility_notice_id
      JOIN apartment a ON a.id = c.apartment_id
      """ + ChargeSettlement.paidLateral("c", "utility_charge_id");

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "serviceMonth", "n.service_month",
      "apartmentCode", "a.code",
      "utilityType", "n.utility_type",
      "amountDue", "c.amount_due");

  public record Filter(LocalDate serviceMonth, UtilityType utilityType,
      MandatoryChargeLifecycleStatus status, MandatoryChargePaymentStatus paymentStatus,
      UUID apartmentId) {}

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public UtilityChargeRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<UtilityChargeResponse> findAll(Filter filter, LocalDate today, Sort sort, int limit,
      long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit).addValue("offset", offset);
    String where = where(filter, today, params);
    return named.query("SELECT " + COLUMNS + FROM + where + " ORDER BY " + orderBy(sort)
        + " LIMIT :limit OFFSET :offset", params, (rs, row) -> map(rs, today));
  }

  public long count(Filter filter, LocalDate today) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(filter, today, params);
    Long count = named.queryForObject("SELECT count(*) " + FROM + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<UtilityChargeResponse> findById(UUID id, LocalDate today) {
    return jdbc.query("SELECT " + COLUMNS + FROM + " WHERE c.id = ?", (rs, row) -> map(rs, today), id)
        .stream().findFirst();
  }

  private String where(Filter filter, LocalDate today, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (filter.serviceMonth() != null) {
      where.append(" AND n.service_month = :month");
      params.addValue("month", filter.serviceMonth(), Types.DATE);
    }
    if (filter.utilityType() != null) {
      where.append(" AND n.utility_type = :type");
      params.addValue("type", filter.utilityType().name());
    }
    if (filter.status() != null) {
      where.append(" AND c.lifecycle_status = :status");
      params.addValue("status", filter.status().name());
    }
    if (filter.apartmentId() != null) {
      where.append(" AND c.apartment_id = :apartmentId");
      params.addValue("apartmentId", filter.apartmentId());
    }
    ChargeSettlement.appendFilter(where, params, filter.paymentStatus(), today, "c.amount_due",
        "n.due_date");
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "n.service_month DESC, a.code ASC, n.utility_type ASC, c.id ASC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", c.id ASC").toString();
  }

  private UtilityChargeResponse map(ResultSet rs, LocalDate today) throws SQLException {
    long amountDue = rs.getLong("amount_due");
    long paid = rs.getLong("paid_amount");
    LocalDate dueDate = rs.getObject("due_date", LocalDate.class);
    OffsetDateTime voided = rs.getObject("voided_at", OffsetDateTime.class);
    return new UtilityChargeResponse(
        rs.getObject("id", UUID.class),
        rs.getObject("utility_notice_id", UUID.class),
        rs.getObject("apartment_id", UUID.class),
        rs.getString("apartment_code"),
        rs.getObject("owner_person_id", UUID.class),
        UtilityType.valueOf(rs.getString("utility_type")),
        rs.getObject("service_month", LocalDate.class),
        rs.getString("provider"),
        dueDate,
        amountDue,
        MandatoryChargeLifecycleStatus.valueOf(rs.getString("lifecycle_status")),
        ChargeSettlement.status(amountDue, paid, dueDate, today),
        paid,
        Math.max(0, amountDue - paid),
        voided == null ? null : voided.toInstant(),
        rs.getString("void_reason"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }
}
