package vn.bluemoon.fee.collection.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.fee.collection.ChargeFamily;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.collection.ReceiptStatus;
import vn.bluemoon.fee.collection.dto.PaymentAllocationResponse;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.utility.UtilityType;
import vn.bluemoon.fee.collection.dto.PaymentReceiptResponse;
import vn.bluemoon.fee.collection.dto.ReceiptReversalResponse;
import vn.bluemoon.fee.rate.FeeCode;

@Repository
public class PaymentReceiptRepository {
  private static final String SELECT = """
      SELECT r.id, r.receipt_number, r.total_amount, r.paid_at, r.payment_method,
             r.payment_reference, r.payer_name, r.payer_person_id, r.collected_by, r.note,
             r.created_at, rev.id AS reversal_id, rev.reason AS reversal_reason,
             rev.reversed_at, rev.reversed_by
      FROM payment_receipt r
      LEFT JOIN payment_receipt_reversal rev ON rev.payment_receipt_id = r.id
      """;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "paidAt", "r.paid_at",
      "receiptNumber", "r.receipt_number",
      "totalAmount", "r.total_amount");

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public PaymentReceiptRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  /**
   * Locks the charges of one family in id order, so concurrent receipts over overlapping charges
   * queue instead of deadlocking, and so a void (which locks the same row) cannot interleave with a
   * payment. Callers lock families in the fixed order mandatory, parking, utility.
   */
  public List<LockedPaymentCharge> lockCharges(ChargeFamily family, Collection<UUID> ids) {
    if (ids.isEmpty()) return List.of();
    String sql = switch (family) {
      case MANDATORY -> "SELECT m.id, m.lifecycle_status, m.amount_due FROM mandatory_charge m"
          + " WHERE m.id = ANY (?) ORDER BY m.id FOR UPDATE OF m";
      case PARKING -> "SELECT m.id, m.lifecycle_status, m.amount_due FROM parking_charge m"
          + " WHERE m.id = ANY (?) ORDER BY m.id FOR UPDATE OF m";
      case UTILITY -> "SELECT m.id, m.lifecycle_status, m.amount_due FROM utility_charge m"
          + " WHERE m.id = ANY (?) ORDER BY m.id FOR UPDATE OF m";
    };
    return jdbc.query(sql, (rs, row) -> new LockedPaymentCharge(rs.getObject("id", UUID.class),
        "ACTIVE".equals(rs.getString("lifecycle_status")), rs.getLong("amount_due")),
        (Object) ids.toArray(UUID[]::new));
  }

  /** Net allocated amount per charge of one family from receipts that have no reversal. */
  public Map<UUID, Long> netPaidByCharge(ChargeFamily family, Collection<UUID> chargeIds) {
    Map<UUID, Long> result = new HashMap<>();
    if (chargeIds.isEmpty()) return result;
    String column = switch (family) {
      case MANDATORY -> "mandatory_charge_id";
      case PARKING -> "parking_charge_id";
      case UTILITY -> "utility_charge_id";
    };
    jdbc.query("SELECT pa." + column + " AS charge_id, sum(pa.amount) AS paid"
        + " FROM payment_allocation pa WHERE pa." + column + " = ANY (?)"
        + " AND NOT EXISTS (SELECT 1 FROM payment_receipt_reversal rev"
        + " WHERE rev.payment_receipt_id = pa.payment_receipt_id) GROUP BY pa." + column,
        rs -> {
          result.put(rs.getObject("charge_id", UUID.class), rs.getLong("paid"));
        }, (Object) chargeIds.toArray(UUID[]::new));
    return result;
  }

  public UUID insertReceipt(long totalAmount, Instant paidAt, PaymentMethod method,
      String reference, String payerName, UUID payerPersonId, UUID collectedBy, String note) {
    return jdbc.queryForObject("""
        INSERT INTO payment_receipt
          (total_amount, paid_at, payment_method, payment_reference, payer_name,
           payer_person_id, collected_by, note)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        RETURNING id
        """, UUID.class, totalAmount, OffsetDateTime.ofInstant(paidAt, java.time.ZoneOffset.UTC),
        method.name(), reference, payerName, payerPersonId, collectedBy, note);
  }

  public void insertAllocation(UUID receiptId, ChargeFamily family, UUID chargeId, long amount) {
    String column = switch (family) {
      case MANDATORY -> "mandatory_charge_id";
      case PARKING -> "parking_charge_id";
      case UTILITY -> "utility_charge_id";
    };
    jdbc.update("INSERT INTO payment_allocation (payment_receipt_id, charge_family, " + column
        + ", amount) VALUES (?, ?, ?, ?)", receiptId, family.name(), chargeId, amount);
  }

  public Optional<PaymentReceiptResponse> findById(UUID id) {
    List<PaymentReceiptResponse> receipts = jdbc.query(
        SELECT + " WHERE r.id = ?", this::map, id);
    if (receipts.isEmpty()) return Optional.empty();
    return Optional.of(attachAllocations(receipts).get(0));
  }

  public List<PaymentReceiptResponse> findAll(ReceiptFilter filter, Sort sort, int limit,
      long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit).addValue("offset", offset);
    String where = where(filter, params);
    List<PaymentReceiptResponse> receipts = named.query(SELECT + where + " ORDER BY "
        + orderBy(sort) + " LIMIT :limit OFFSET :offset", params, this::map);
    return attachAllocations(receipts);
  }

  public long count(ReceiptFilter filter) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(filter, params);
    Long count = named.queryForObject("""
        SELECT count(*) FROM payment_receipt r
        LEFT JOIN payment_receipt_reversal rev ON rev.payment_receipt_id = r.id
        """ + where, params, Long.class);
    return count == null ? 0 : count;
  }

  /** Locks the receipt row so two concurrent reversals serialize before the unique guard. */
  public boolean lockReceipt(UUID id) {
    return !jdbc.query("SELECT id FROM payment_receipt WHERE id = ? FOR UPDATE",
        (rs, row) -> rs.getObject("id", UUID.class), id).isEmpty();
  }

  public boolean isReversed(UUID id) {
    Boolean reversed = jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM payment_receipt_reversal WHERE payment_receipt_id = ?)",
        Boolean.class, id);
    return Boolean.TRUE.equals(reversed);
  }

  public void insertReversal(UUID receiptId, String reason, UUID reversedBy) {
    jdbc.update("""
        INSERT INTO payment_receipt_reversal (payment_receipt_id, reason, reversed_by)
        VALUES (?, ?, ?)
        """, receiptId, reason, reversedBy);
  }

  private String where(ReceiptFilter filter, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    ReceiptSql.commonFilters(where, filter, params);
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

  private List<PaymentReceiptResponse> attachAllocations(List<PaymentReceiptResponse> receipts) {
    if (receipts.isEmpty()) return receipts;
    UUID[] ids = receipts.stream().map(PaymentReceiptResponse::id).toArray(UUID[]::new);
    Map<UUID, List<PaymentAllocationResponse>> byReceipt = new HashMap<>();
    jdbc.query("""
        SELECT pa.payment_receipt_id, pa.id, pa.charge_family, pa.mandatory_charge_id,
               pa.parking_charge_id, pa.utility_charge_id, pa.amount,
               a.id AS apartment_id, a.code AS apartment_code,
               COALESCE(mc.billing_month, pk.billing_month, uc.service_month) AS service_month,
               m.fee_code, pk.fee_code AS vehicle_fee_code, pk.vehicle_registration_id,
               uc.utility_type, uc.provider
        FROM payment_allocation pa
        LEFT JOIN mandatory_charge m ON m.id = pa.mandatory_charge_id
        LEFT JOIN billing_cycle mc ON mc.id = m.billing_cycle_id
        LEFT JOIN parking_charge pk ON pk.id = pa.parking_charge_id
        LEFT JOIN utility_charge uc ON uc.id = pa.utility_charge_id
        JOIN apartment a ON a.id = COALESCE(m.apartment_id, pk.apartment_id, uc.apartment_id)
        WHERE pa.payment_receipt_id = ANY (?)
        ORDER BY a.code, service_month, pa.charge_family, COALESCE(m.fee_code, pk.fee_code, uc.utility_type), pa.id
        """, rs -> {
          ChargeFamily family = ChargeFamily.valueOf(rs.getString("charge_family"));
          LocalDate month = rs.getObject("service_month", LocalDate.class);
          String vehicleFeeCode = rs.getString("vehicle_fee_code");
          String utilityType = rs.getString("utility_type");
          byReceipt.computeIfAbsent(rs.getObject("payment_receipt_id", UUID.class),
              key -> new ArrayList<>()).add(new PaymentAllocationResponse(
                  rs.getObject("id", UUID.class),
                  family,
                  month,
                  rs.getObject("mandatory_charge_id", UUID.class),
                  rs.getObject("parking_charge_id", UUID.class),
                  rs.getObject("utility_charge_id", UUID.class),
                  rs.getObject("apartment_id", UUID.class),
                  rs.getString("apartment_code"),
                  family == ChargeFamily.UTILITY ? null : month,
                  family == ChargeFamily.MANDATORY ? FeeCode.valueOf(rs.getString("fee_code")) : null,
                  vehicleFeeCode == null ? null : ParkingFeeCode.valueOf(vehicleFeeCode),
                  rs.getObject("vehicle_registration_id", UUID.class),
                  utilityType == null ? null : UtilityType.valueOf(utilityType),
                  rs.getString("provider"),
                  rs.getLong("amount")));
        }, (Object) ids);
    return receipts.stream()
        .map(receipt -> receipt.withAllocations(byReceipt.getOrDefault(receipt.id(), List.of())))
        .toList();
  }

  private PaymentReceiptResponse map(ResultSet rs, int row) throws SQLException {
    boolean reversed = rs.getObject("reversal_id") != null;
    ReceiptReversalResponse reversal = reversed
        ? new ReceiptReversalResponse(rs.getString("reversal_reason"),
            rs.getObject("reversed_at", OffsetDateTime.class).toInstant(),
            rs.getObject("reversed_by", UUID.class))
        : null;
    return new PaymentReceiptResponse(
        rs.getObject("id", UUID.class),
        rs.getString("receipt_number"),
        rs.getLong("total_amount"),
        rs.getObject("paid_at", OffsetDateTime.class).toInstant(),
        PaymentMethod.valueOf(rs.getString("payment_method")),
        rs.getString("payment_reference"),
        rs.getString("payer_name"),
        rs.getObject("payer_person_id", UUID.class),
        rs.getObject("collected_by", UUID.class),
        rs.getString("note"),
        reversed ? ReceiptStatus.REVERSED : ReceiptStatus.EFFECTIVE,
        List.of(),
        reversal,
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }
}
