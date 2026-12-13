package vn.bluemoon.fee.collection.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.collection.ReceiptStatus;
import vn.bluemoon.fee.collection.dto.ContributionReceiptResponse;
import vn.bluemoon.fee.collection.dto.ReceiptReversalResponse;

@Repository
public class ContributionReceiptRepository {
  private static final String SELECT = """
      SELECT r.id, r.receipt_number, r.contribution_campaign_id, k.name AS campaign_name,
             o.household_id, r.household_occupancy_id, o.apartment_id, a.code AS apartment_code,
             r.amount, r.paid_at, r.payment_method, r.payment_reference, r.payer_name,
             r.payer_person_id, r.collected_by, r.note, r.created_at,
             rev.id AS reversal_id, rev.reason AS reversal_reason, rev.reversed_at, rev.reversed_by
      FROM contribution_receipt r
      JOIN contribution_campaign k ON k.id = r.contribution_campaign_id
      JOIN household_occupancy o ON o.id = r.household_occupancy_id
      JOIN apartment a ON a.id = o.apartment_id
      LEFT JOIN contribution_receipt_reversal rev ON rev.contribution_receipt_id = r.id
      """;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "paidAt", "r.paid_at",
      "receiptNumber", "r.receipt_number",
      "amount", "r.amount");

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public ContributionReceiptRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public UUID insert(UUID campaignId, UUID occupancyId, long amount, Instant paidAt,
      PaymentMethod method, String reference, String payerName, UUID payerPersonId,
      UUID collectedBy, String note) {
    return jdbc.queryForObject("""
        INSERT INTO contribution_receipt
          (contribution_campaign_id, household_occupancy_id, amount, paid_at, payment_method,
           payment_reference, payer_name, payer_person_id, collected_by, note)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        RETURNING id
        """, UUID.class, campaignId, occupancyId, amount,
        OffsetDateTime.ofInstant(paidAt, ZoneOffset.UTC), method.name(), reference, payerName,
        payerPersonId, collectedBy, note);
  }

  public Optional<ContributionReceiptResponse> findById(UUID id) {
    return jdbc.query(SELECT + " WHERE r.id = ?", this::map, id).stream().findFirst();
  }

  public List<ContributionReceiptResponse> findAll(ReceiptFilter filter, Sort sort, int limit,
      long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit).addValue("offset", offset);
    String where = where(filter, params);
    return named.query(SELECT + where + " ORDER BY " + orderBy(sort)
        + " LIMIT :limit OFFSET :offset", params, this::map);
  }

  public long count(ReceiptFilter filter) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(filter, params);
    Long count = named.queryForObject("""
        SELECT count(*) FROM contribution_receipt r
        JOIN household_occupancy o ON o.id = r.household_occupancy_id
        LEFT JOIN contribution_receipt_reversal rev ON rev.contribution_receipt_id = r.id
        """ + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public boolean lockReceipt(UUID id) {
    return !jdbc.query("SELECT id FROM contribution_receipt WHERE id = ? FOR UPDATE",
        (rs, row) -> rs.getObject("id", UUID.class), id).isEmpty();
  }

  public boolean isReversed(UUID id) {
    Boolean reversed = jdbc.queryForObject("""
        SELECT EXISTS (SELECT 1 FROM contribution_receipt_reversal
                       WHERE contribution_receipt_id = ?)
        """, Boolean.class, id);
    return Boolean.TRUE.equals(reversed);
  }

  public void insertReversal(UUID receiptId, String reason, UUID reversedBy) {
    jdbc.update("""
        INSERT INTO contribution_receipt_reversal (contribution_receipt_id, reason, reversed_by)
        VALUES (?, ?, ?)
        """, receiptId, reason, reversedBy);
  }

  private String where(ReceiptFilter filter, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    ReceiptSql.commonFilters(where, filter, params);
    if (filter.campaignId() != null) {
      where.append(" AND r.contribution_campaign_id = :campaignId");
      params.addValue("campaignId", filter.campaignId());
    }
    if (filter.householdId() != null) {
      where.append(" AND o.household_id = :householdId");
      params.addValue("householdId", filter.householdId());
    }
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "r.paid_at DESC, r.id DESC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", r.id DESC").toString();
  }

  private ContributionReceiptResponse map(ResultSet rs, int row) throws SQLException {
    boolean reversed = rs.getObject("reversal_id") != null;
    ReceiptReversalResponse reversal = reversed
        ? new ReceiptReversalResponse(rs.getString("reversal_reason"),
            rs.getObject("reversed_at", OffsetDateTime.class).toInstant(),
            rs.getObject("reversed_by", UUID.class))
        : null;
    return new ContributionReceiptResponse(
        rs.getObject("id", UUID.class),
        rs.getString("receipt_number"),
        rs.getObject("contribution_campaign_id", UUID.class),
        rs.getString("campaign_name"),
        rs.getObject("household_id", UUID.class),
        rs.getObject("household_occupancy_id", UUID.class),
        rs.getObject("apartment_id", UUID.class),
        rs.getString("apartment_code"),
        rs.getLong("amount"),
        rs.getObject("paid_at", OffsetDateTime.class).toInstant(),
        PaymentMethod.valueOf(rs.getString("payment_method")),
        rs.getString("payment_reference"),
        rs.getString("payer_name"),
        rs.getObject("payer_person_id", UUID.class),
        rs.getObject("collected_by", UUID.class),
        rs.getString("note"),
        reversed ? ReceiptStatus.REVERSED : ReceiptStatus.EFFECTIVE,
        reversal,
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }
}
