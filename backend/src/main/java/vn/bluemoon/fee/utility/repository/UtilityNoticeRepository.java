package vn.bluemoon.fee.utility.repository;

import java.math.BigDecimal;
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
import vn.bluemoon.fee.utility.UtilityType;
import vn.bluemoon.fee.utility.dto.UtilityNoticeResponse;

@Repository
public class UtilityNoticeRepository {
  private static final String SELECT = """
      SELECT n.id, n.apartment_id, a.code AS apartment_code, n.utility_type, n.service_month,
             n.provider, n.provider_reference, n.amount_vnd, n.due_date, n.reading_from,
             n.reading_to, n.lifecycle_status, n.replaces_notice_id, c.id AS charge_id,
             n.voided_at, n.void_reason, n.created_at
      FROM utility_notice n
      JOIN apartment a ON a.id = n.apartment_id
      JOIN utility_charge c ON c.utility_notice_id = n.id
      """;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "serviceMonth", "n.service_month",
      "apartmentCode", "a.code",
      "utilityType", "n.utility_type",
      "amountVnd", "n.amount_vnd",
      "createdAt", "n.created_at");

  public record Filter(LocalDate serviceMonth, UtilityType utilityType,
      MandatoryChargeLifecycleStatus status, UUID apartmentId, String provider) {}

  /** The apartment columns a posting needs; {@code ownerPersonId} is the owner on the posting date. */
  public record ApartmentSubject(UUID id, String code, boolean retired, UUID ownerPersonId) {}

  public record LockedNotice(UUID id, UUID apartmentId, UtilityType utilityType, LocalDate serviceMonth,
      String provider, MandatoryChargeLifecycleStatus status, UUID chargeId) {}

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public UtilityNoticeRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<UtilityNoticeResponse> findAll(Filter filter, Sort sort, int limit, long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit).addValue("offset", offset);
    String where = where(filter, params);
    return named.query(SELECT + where + " ORDER BY " + orderBy(sort) + " LIMIT :limit OFFSET :offset",
        params, this::map);
  }

  public long count(Filter filter) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(filter, params);
    Long count = named.queryForObject("""
        SELECT count(*) FROM utility_notice n JOIN apartment a ON a.id = n.apartment_id
        """ + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<UtilityNoticeResponse> findById(UUID id) {
    return jdbc.query(SELECT + " WHERE n.id = ?", this::map, id).stream().findFirst();
  }

  public Optional<ApartmentSubject> apartmentOn(UUID apartmentId, LocalDate date) {
    return jdbc.query("""
        SELECT a.id, a.code, a.retired_at IS NOT NULL AS retired, o.owner_person_id
        FROM apartment a
        LEFT JOIN apartment_ownership o ON o.apartment_id = a.id AND o.valid_period @> CAST(? AS date)
        WHERE a.id = ?
        """, (rs, row) -> new ApartmentSubject(rs.getObject("id", UUID.class), rs.getString("code"),
        rs.getBoolean("retired"), rs.getObject("owner_person_id", UUID.class)), date, apartmentId)
        .stream().findFirst();
  }

  public boolean activeDuplicateExists(UUID apartmentId, UtilityType type, LocalDate month, String provider) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (SELECT 1 FROM utility_notice
          WHERE apartment_id = ? AND utility_type = ? AND service_month = ?
            AND lower(provider) = lower(?) AND lifecycle_status = 'ACTIVE')
        """, Boolean.class, apartmentId, type.name(), month, provider));
  }

  public UUID insertNotice(UUID apartmentId, UtilityType type, LocalDate month, String provider,
      String providerReference, long amountVnd, LocalDate dueDate, BigDecimal readingFrom,
      BigDecimal readingTo, UUID replacesNoticeId, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO utility_notice
          (apartment_id, utility_type, service_month, provider, provider_reference, amount_vnd,
           due_date, reading_from, reading_to, replaces_notice_id, created_by)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        RETURNING id
        """, UUID.class, apartmentId, type.name(), month, provider, providerReference, amountVnd,
        dueDate, readingFrom, readingTo, replacesNoticeId, actor);
  }

  public UUID insertCharge(UUID noticeId, UUID apartmentId, UUID ownerPersonId, long amountDue, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO utility_charge (utility_notice_id, apartment_id, owner_person_id, amount_due, created_by)
        VALUES (?, ?, ?, ?, ?) RETURNING id
        """, UUID.class, noticeId, apartmentId, ownerPersonId, amountDue, actor);
  }

  /** Locks the notice and its charge (notice first); payments only lock charges, so no cycle exists. */
  public Optional<LockedNotice> lockNotice(UUID id) {
    Optional<LockedNotice> notice = jdbc.query("""
        SELECT n.id, n.apartment_id, n.utility_type, n.service_month, n.provider,
               n.lifecycle_status, c.id AS charge_id
        FROM utility_notice n JOIN utility_charge c ON c.utility_notice_id = n.id
        WHERE n.id = ? FOR UPDATE OF n
        """, (rs, row) -> new LockedNotice(rs.getObject("id", UUID.class),
        rs.getObject("apartment_id", UUID.class), UtilityType.valueOf(rs.getString("utility_type")),
        rs.getObject("service_month", LocalDate.class), rs.getString("provider"),
        MandatoryChargeLifecycleStatus.valueOf(rs.getString("lifecycle_status")),
        rs.getObject("charge_id", UUID.class)), id).stream().findFirst();
    notice.ifPresent(n -> jdbc.queryForList("SELECT id FROM utility_charge WHERE id = ? FOR UPDATE",
        UUID.class, n.chargeId()));
    return notice;
  }

  public boolean hasReplacement(UUID noticeId) {
    return Boolean.TRUE.equals(jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM utility_notice WHERE replaces_notice_id = ?)", Boolean.class,
        noticeId));
  }

  public boolean hasEffectiveAllocation(UUID chargeId) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM payment_allocation pa
          WHERE pa.utility_charge_id = ?
            AND NOT EXISTS (
              SELECT 1 FROM payment_receipt_reversal r WHERE r.payment_receipt_id = pa.payment_receipt_id))
        """, Boolean.class, chargeId));
  }

  public void voidNoticeAndCharge(UUID noticeId, UUID chargeId, String reason, UUID actor) {
    jdbc.update("""
        UPDATE utility_notice SET lifecycle_status = 'VOID', voided_at = CURRENT_TIMESTAMP,
          voided_by = ?, void_reason = ? WHERE id = ?
        """, actor, reason, noticeId);
    jdbc.update("""
        UPDATE utility_charge SET lifecycle_status = 'VOID', voided_at = CURRENT_TIMESTAMP,
          voided_by = ?, void_reason = ? WHERE id = ?
        """, actor, reason, chargeId);
  }

  private String where(Filter filter, MapSqlParameterSource params) {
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
      where.append(" AND n.lifecycle_status = :status");
      params.addValue("status", filter.status().name());
    }
    if (filter.apartmentId() != null) {
      where.append(" AND n.apartment_id = :apartmentId");
      params.addValue("apartmentId", filter.apartmentId());
    }
    if (filter.provider() != null) {
      where.append(" AND position(lower(:provider) in lower(n.provider)) > 0");
      params.addValue("provider", filter.provider());
    }
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "n.service_month DESC, a.code ASC, n.utility_type ASC, n.id ASC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", n.id ASC").toString();
  }

  private UtilityNoticeResponse map(ResultSet rs, int row) throws SQLException {
    OffsetDateTime voided = rs.getObject("voided_at", OffsetDateTime.class);
    return new UtilityNoticeResponse(
        rs.getObject("id", UUID.class),
        rs.getObject("apartment_id", UUID.class),
        rs.getString("apartment_code"),
        UtilityType.valueOf(rs.getString("utility_type")),
        rs.getObject("service_month", LocalDate.class),
        rs.getString("provider"),
        rs.getString("provider_reference"),
        rs.getLong("amount_vnd"),
        rs.getObject("due_date", LocalDate.class),
        rs.getBigDecimal("reading_from"),
        rs.getBigDecimal("reading_to"),
        MandatoryChargeLifecycleStatus.valueOf(rs.getString("lifecycle_status")),
        rs.getObject("replaces_notice_id", UUID.class),
        rs.getObject("charge_id", UUID.class),
        voided == null ? null : voided.toInstant(),
        rs.getString("void_reason"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }
}
