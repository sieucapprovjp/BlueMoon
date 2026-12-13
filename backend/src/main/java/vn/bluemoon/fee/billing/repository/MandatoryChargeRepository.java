package vn.bluemoon.fee.billing.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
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
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.billing.dto.MandatoryChargeResponse;
import vn.bluemoon.fee.rate.FeeCode;

@Repository
public class MandatoryChargeRepository {
  private static final String COLUMNS = """
      m.id, m.billing_cycle_id, c.billing_month, c.due_date,
      m.apartment_id, a.code AS apartment_code, m.owner_person_id,
      m.fee_rate_id, m.fee_code, m.area_square_meters, m.rate_vnd_per_square_meter,
      m.amount_due, m.lifecycle_status, m.replaces_charge_id, m.voided_at,
      m.void_reason, m.created_at, p.paid AS paid_amount
      """;

  private static final String FROM = """
      FROM mandatory_charge m
      JOIN billing_cycle c ON c.id = m.billing_cycle_id
      JOIN apartment a ON a.id = m.apartment_id
      LEFT JOIN LATERAL (
        SELECT COALESCE(sum(pa.amount), 0) AS paid
        FROM payment_allocation pa
        JOIN payment_receipt pr ON pr.id = pa.payment_receipt_id
        WHERE pa.mandatory_charge_id = m.id
          AND NOT EXISTS (
            SELECT 1 FROM payment_receipt_reversal r
            WHERE r.payment_receipt_id = pr.id
          )
      ) p ON TRUE
      """;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "billingMonth", "c.billing_month",
      "apartmentCode", "a.code",
      "feeCode", "m.fee_code",
      "amountDue", "m.amount_due");

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public MandatoryChargeRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<MandatoryChargeResponse> findAll(LocalDate billingMonth, FeeCode feeCode,
      MandatoryChargeLifecycleStatus status, MandatoryChargePaymentStatus paymentStatus,
      LocalDate today, Sort sort, int limit, long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit)
        .addValue("offset", offset);
    String where = where(billingMonth, feeCode, status, paymentStatus, today, params);
    return named.query("SELECT " + COLUMNS + FROM + where
        + " ORDER BY " + orderBy(sort) + " LIMIT :limit OFFSET :offset", params,
        (rs, row) -> map(rs, today));
  }

  public long count(LocalDate billingMonth, FeeCode feeCode,
      MandatoryChargeLifecycleStatus status, MandatoryChargePaymentStatus paymentStatus,
      LocalDate today) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(billingMonth, feeCode, status, paymentStatus, today, params);
    Long count = named.queryForObject(
        "SELECT count(*)" + FROM + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<MandatoryChargeResponse> findById(UUID id, LocalDate today) {
    return jdbc.query("SELECT " + COLUMNS + FROM + " WHERE m.id = ?",
        (rs, row) -> map(rs, today), id).stream().findFirst();
  }

  public Optional<LockedCharge> findLockedById(UUID id) {
    return jdbc.query("""
        SELECT m.id, m.billing_cycle_id, c.billing_month, m.apartment_id,
          m.owner_person_id, m.fee_rate_id, m.fee_code, m.lifecycle_status
        FROM mandatory_charge m
        JOIN billing_cycle c ON c.id = m.billing_cycle_id
        WHERE m.id = ?
        FOR UPDATE OF m
        """, (rs, row) -> new LockedCharge(
            rs.getObject("id", UUID.class),
            rs.getObject("billing_cycle_id", UUID.class),
            rs.getObject("billing_month", LocalDate.class),
            rs.getObject("apartment_id", UUID.class),
            rs.getObject("owner_person_id", UUID.class),
            rs.getObject("fee_rate_id", UUID.class),
            FeeCode.valueOf(rs.getString("fee_code")),
            MandatoryChargeLifecycleStatus.valueOf(rs.getString("lifecycle_status"))), id)
        .stream().findFirst();
  }

  public boolean hasEffectiveAllocation(UUID chargeId) {
    Boolean result = jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM payment_allocation pa
          JOIN payment_receipt pr ON pr.id = pa.payment_receipt_id
          WHERE pa.mandatory_charge_id = ?
            AND NOT EXISTS (
              SELECT 1 FROM payment_receipt_reversal r
              WHERE r.payment_receipt_id = pr.id
            )
        )
        """, Boolean.class, chargeId);
    return Boolean.TRUE.equals(result);
  }

  public boolean hasReplacement(UUID chargeId) {
    Boolean result = jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM mandatory_charge WHERE replaces_charge_id = ?)",
        Boolean.class, chargeId);
    return Boolean.TRUE.equals(result);
  }

  public void voidCharge(UUID id, String reason) {
    jdbc.update("""
        UPDATE mandatory_charge
        SET lifecycle_status = 'VOID',
            voided_at = CURRENT_TIMESTAMP,
            voided_by = ?,
            void_reason = ?
        WHERE id = ?
        """, CurrentActor.accountIdOrNull(), reason, id);
  }

  public UUID insert(UUID billingCycleId, UUID apartmentId, UUID ownerPersonId, UUID feeRateId,
      FeeCode feeCode, BigDecimal areaSquareMeters, long rateVndPerSquareMeter, long amountDue,
      UUID replacesChargeId) {
    return jdbc.queryForObject("""
        INSERT INTO mandatory_charge
          (billing_cycle_id, apartment_id, owner_person_id, fee_rate_id, fee_code,
           area_square_meters, rate_vnd_per_square_meter, amount_due, replaces_charge_id,
           created_by)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        RETURNING id
        """, UUID.class, billingCycleId, apartmentId, ownerPersonId, feeRateId, feeCode.name(),
        areaSquareMeters, rateVndPerSquareMeter, amountDue, replacesChargeId,
        CurrentActor.accountIdOrNull());
  }

  private String where(LocalDate billingMonth, FeeCode feeCode,
      MandatoryChargeLifecycleStatus status, MandatoryChargePaymentStatus paymentStatus,
      LocalDate today, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (billingMonth != null) {
      where.append(" AND c.billing_month = :month");
      params.addValue("month", billingMonth, Types.DATE);
    }
    if (feeCode != null) {
      where.append(" AND m.fee_code = :code");
      params.addValue("code", feeCode.name());
    }
    if (status != null) {
      where.append(" AND m.lifecycle_status = :status");
      params.addValue("status", status.name());
    }
    if (paymentStatus != null) {
      params.addValue("today", today, Types.DATE);
      switch (paymentStatus) {
        case PAID -> where.append(" AND p.paid >= m.amount_due");
        case OVERDUE -> where.append(
            " AND p.paid < m.amount_due AND CAST(:today AS date) > c.due_date");
        case PARTIALLY_PAID -> where.append(
            " AND p.paid > 0 AND p.paid < m.amount_due AND CAST(:today AS date) <= c.due_date");
        case UNPAID -> where.append(
            " AND p.paid = 0 AND m.amount_due > 0 AND CAST(:today AS date) <= c.due_date");
      }
    }
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) {
      return "c.billing_month DESC, a.code ASC, m.fee_code ASC, m.id ASC";
    }
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", m.id ASC").toString();
  }

  private MandatoryChargeResponse map(ResultSet rs, LocalDate today) throws SQLException {
    long amountDue = rs.getLong("amount_due");
    long paidAmount = rs.getLong("paid_amount");
    long outstandingAmount = Math.max(0, amountDue - paidAmount);
    LocalDate dueDate = rs.getObject("due_date", LocalDate.class);
    OffsetDateTime voided = rs.getObject("voided_at", OffsetDateTime.class);
    Instant voidedAt = voided == null ? null : voided.toInstant();
    return new MandatoryChargeResponse(
        rs.getObject("id", UUID.class),
        rs.getObject("billing_cycle_id", UUID.class),
        rs.getObject("billing_month", LocalDate.class),
        dueDate,
        rs.getObject("apartment_id", UUID.class),
        rs.getString("apartment_code"),
        rs.getObject("owner_person_id", UUID.class),
        rs.getObject("fee_rate_id", UUID.class),
        FeeCode.valueOf(rs.getString("fee_code")),
        rs.getObject("area_square_meters", BigDecimal.class),
        rs.getLong("rate_vnd_per_square_meter"),
        amountDue,
        MandatoryChargeLifecycleStatus.valueOf(rs.getString("lifecycle_status")),
        paymentStatus(amountDue, paidAmount, dueDate, today),
        paidAmount,
        outstandingAmount,
        rs.getObject("replaces_charge_id", UUID.class),
        voidedAt,
        rs.getString("void_reason"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }

  private MandatoryChargePaymentStatus paymentStatus(long amountDue, long paidAmount,
      LocalDate dueDate, LocalDate today) {
    if (paidAmount >= amountDue) return MandatoryChargePaymentStatus.PAID;
    if (today.isAfter(dueDate)) return MandatoryChargePaymentStatus.OVERDUE;
    if (paidAmount > 0) return MandatoryChargePaymentStatus.PARTIALLY_PAID;
    return MandatoryChargePaymentStatus.UNPAID;
  }
}
