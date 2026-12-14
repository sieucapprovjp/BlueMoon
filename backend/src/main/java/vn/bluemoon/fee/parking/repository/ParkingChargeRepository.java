package vn.bluemoon.fee.parking.repository;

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
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.common.ChargeSettlement;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.VehicleType;
import vn.bluemoon.fee.parking.dto.ParkingChargeResponse;

@Repository
public class ParkingChargeRepository {
  private static final String COLUMNS = """
      pc.id, pc.billing_cycle_id, pc.billing_month, pc.due_date, pc.apartment_id, a.code AS apartment_code,
      pc.owner_person_id, pc.vehicle_id, pc.vehicle_registration_id, pc.plate_number, pc.vehicle_type,
      pc.fee_rate_id, pc.fee_code, pc.rate_vnd_per_vehicle, pc.amount_due, pc.lifecycle_status,
      pc.replaces_charge_id, pc.voided_at, pc.void_reason, pc.created_at, p.paid AS paid_amount
      """;
  private static final String FROM = """
      FROM parking_charge pc
      JOIN apartment a ON a.id = pc.apartment_id
      """ + ChargeSettlement.paidLateral("pc", "parking_charge_id");
  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "billingMonth", "pc.billing_month",
      "plateNumber", "pc.plate_number",
      "apartmentCode", "a.code",
      "amountDue", "pc.amount_due");

  public record Filter(LocalDate billingMonth, MandatoryChargeLifecycleStatus status, UUID apartmentId,
      UUID householdId) {}

  /** The columns a void or replacement needs, locked for the transaction. */
  public record LockedParkingCharge(UUID id, UUID billingCycleId, LocalDate billingMonth,
      UUID vehicleRegistrationId, ParkingFeeCode feeCode, MandatoryChargeLifecycleStatus status) {}

  /** The billing cycle of a month with its parking-confirmation marker. */
  public record Cycle(UUID id, LocalDate billingMonth, LocalDate dueDate, boolean parkingConfirmed) {}

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public ParkingChargeRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<ParkingChargeResponse> findAll(Filter filter, LocalDate today, Sort sort, int limit,
      long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit).addValue("offset", offset);
    String where = where(filter, params);
    return named.query("SELECT " + COLUMNS + FROM + where + " ORDER BY " + orderBy(sort)
        + " LIMIT :limit OFFSET :offset", params, (rs, row) -> map(rs, today));
  }

  public long count(Filter filter) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(filter, params);
    Long count = named.queryForObject("SELECT count(*) " + FROM + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<ParkingChargeResponse> findById(UUID id, LocalDate today) {
    return jdbc.query("SELECT " + COLUMNS + FROM + " WHERE pc.id = ?", (rs, row) -> map(rs, today), id)
        .stream().findFirst();
  }

  /** The active charges of one billing cycle, ordered like the list. */
  public List<ParkingChargeResponse> findActiveByCycle(UUID cycleId, LocalDate today) {
    return jdbc.query("SELECT " + COLUMNS + FROM + """
         WHERE pc.billing_cycle_id = ? AND pc.lifecycle_status = 'ACTIVE'
         ORDER BY a.code ASC, pc.plate_number ASC, pc.id ASC
        """, (rs, row) -> map(rs, today), cycleId);
  }

  public Optional<UUID> findReplacementId(UUID chargeId) {
    return jdbc.query("SELECT id FROM parking_charge WHERE replaces_charge_id = ?",
        (rs, row) -> rs.getObject("id", UUID.class), chargeId).stream().findFirst();
  }

  public Optional<LockedParkingCharge> lockCharge(UUID id) {
    return jdbc.query("""
        SELECT id, billing_cycle_id, billing_month, vehicle_registration_id, fee_code, lifecycle_status
        FROM parking_charge WHERE id = ? FOR UPDATE
        """, (rs, row) -> new LockedParkingCharge(rs.getObject("id", UUID.class),
        rs.getObject("billing_cycle_id", UUID.class), rs.getObject("billing_month", LocalDate.class),
        rs.getObject("vehicle_registration_id", UUID.class),
        ParkingFeeCode.valueOf(rs.getString("fee_code")),
        MandatoryChargeLifecycleStatus.valueOf(rs.getString("lifecycle_status"))), id)
        .stream().findFirst();
  }

  public boolean hasEffectiveAllocation(UUID chargeId) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM payment_allocation pa
          WHERE pa.parking_charge_id = ?
            AND NOT EXISTS (
              SELECT 1 FROM payment_receipt_reversal r WHERE r.payment_receipt_id = pa.payment_receipt_id))
        """, Boolean.class, chargeId));
  }

  public void voidCharge(UUID id, String reason, UUID actor) {
    jdbc.update("""
        UPDATE parking_charge SET lifecycle_status = 'VOID', voided_at = CURRENT_TIMESTAMP,
          voided_by = ?, void_reason = ?
        WHERE id = ?
        """, actor, reason, id);
  }

  public UUID insert(Cycle cycle, ParkingReferenceRepository.BillableRegistration subject,
      VehicleFeeRateRepository.RateSnapshot rate, UUID replacesChargeId, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO parking_charge
          (billing_cycle_id, billing_month, due_date, vehicle_registration_id, vehicle_id, household_id,
           apartment_id, owner_person_id, plate_number, vehicle_type, fee_rate_id, fee_code,
           rate_vnd_per_vehicle, amount_due, replaces_charge_id, created_by)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        RETURNING id
        """, UUID.class, cycle.id(), cycle.billingMonth(), cycle.dueDate(), subject.registrationId(),
        subject.vehicleId(), subject.householdId(), subject.apartmentId(), subject.ownerPersonId(),
        subject.plateNumber(), subject.vehicleType().name(), rate.rateId(), rate.feeCode().name(),
        rate.rateVndPerVehicle(), rate.rateVndPerVehicle(), replacesChargeId, actor);
  }

  public Optional<Cycle> findCycleByMonth(LocalDate month) {
    return jdbc.query("""
        SELECT id, billing_month, due_date, parking_confirmed_at IS NOT NULL AS parking_confirmed
        FROM billing_cycle WHERE billing_month = ?
        """, (rs, row) -> cycle(rs), month).stream().findFirst();
  }

  public Optional<Cycle> findCycleById(UUID id) {
    return jdbc.query("""
        SELECT id, billing_month, due_date, parking_confirmed_at IS NOT NULL AS parking_confirmed
        FROM billing_cycle WHERE id = ?
        """, (rs, row) -> cycle(rs), id).stream().findFirst();
  }

  /** Serializes concurrent parking confirmations of one month without blocking cycle readers or FK checks. */
  public void lockCycle(UUID cycleId) {
    jdbc.queryForList("SELECT id FROM billing_cycle WHERE id = ? FOR NO KEY UPDATE", UUID.class, cycleId);
  }

  public void markParkingConfirmed(UUID cycleId, UUID actor) {
    jdbc.update("""
        UPDATE billing_cycle SET parking_confirmed_at = CURRENT_TIMESTAMP, parking_confirmed_by = ?
        WHERE id = ?
        """, actor, cycleId);
  }

  private Cycle cycle(ResultSet rs) throws SQLException {
    return new Cycle(rs.getObject("id", UUID.class), rs.getObject("billing_month", LocalDate.class),
        rs.getObject("due_date", LocalDate.class), rs.getBoolean("parking_confirmed"));
  }

  private String where(Filter filter, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (filter.billingMonth() != null) {
      where.append(" AND pc.billing_month = :month");
      params.addValue("month", filter.billingMonth(), Types.DATE);
    }
    if (filter.status() != null) {
      where.append(" AND pc.lifecycle_status = :status");
      params.addValue("status", filter.status().name());
    }
    if (filter.apartmentId() != null) {
      where.append(" AND pc.apartment_id = :apartmentId");
      params.addValue("apartmentId", filter.apartmentId());
    }
    if (filter.householdId() != null) {
      where.append(" AND pc.household_id = :householdId");
      params.addValue("householdId", filter.householdId());
    }
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "pc.billing_month DESC, a.code ASC, pc.plate_number ASC, pc.id ASC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", pc.id ASC").toString();
  }

  private ParkingChargeResponse map(ResultSet rs, LocalDate today) throws SQLException {
    long amountDue = rs.getLong("amount_due");
    long paid = rs.getLong("paid_amount");
    LocalDate dueDate = rs.getObject("due_date", LocalDate.class);
    OffsetDateTime voided = rs.getObject("voided_at", OffsetDateTime.class);
    Instant voidedAt = voided == null ? null : voided.toInstant();
    return new ParkingChargeResponse(
        rs.getObject("id", UUID.class),
        rs.getObject("billing_cycle_id", UUID.class),
        rs.getObject("billing_month", LocalDate.class),
        dueDate,
        rs.getObject("apartment_id", UUID.class),
        rs.getString("apartment_code"),
        rs.getObject("owner_person_id", UUID.class),
        rs.getObject("vehicle_id", UUID.class),
        rs.getObject("vehicle_registration_id", UUID.class),
        rs.getString("plate_number"),
        VehicleType.valueOf(rs.getString("vehicle_type")),
        rs.getObject("fee_rate_id", UUID.class),
        ParkingFeeCode.valueOf(rs.getString("fee_code")),
        rs.getLong("rate_vnd_per_vehicle"),
        amountDue,
        MandatoryChargeLifecycleStatus.valueOf(rs.getString("lifecycle_status")),
        ChargeSettlement.status(amountDue, paid, dueDate, today),
        paid,
        Math.max(0, amountDue - paid),
        rs.getObject("replaces_charge_id", UUID.class),
        voidedAt,
        rs.getString("void_reason"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }
}
