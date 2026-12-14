package vn.bluemoon.fee.parking.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.fee.parking.VehicleType;

/**
 * Lane F read-only bridge over the approved household, occupancy and ownership tables. It imports no
 * other feature's entity or repository (ADR-020): occupancy and ownership are resolved by date here
 * rather than stored on the registration.
 */
@Repository
public class ParkingReferenceRepository {
  /** A registration covering a month's first day with the apartment and owner resolved for that day. */
  public record BillableRegistration(UUID registrationId, UUID householdId, String plateNumber,
      VehicleType vehicleType, UUID apartmentId, String apartmentCode, UUID ownerPersonId) {
    public boolean withoutOccupancy() {
      return apartmentId == null;
    }

    public boolean ownerless() {
      return apartmentId != null && ownerPersonId == null;
    }
  }

  private static final String BILLABLE = """
      SELECT r.id AS registration_id, r.household_id, v.plate_number, v.vehicle_type,
             a.id AS apartment_id, a.code AS apartment_code, o.owner_person_id
      FROM vehicle_registration r
      JOIN vehicle v ON v.id = r.vehicle_id
      LEFT JOIN household_occupancy occ ON occ.household_id = r.household_id
        AND occ.valid_period @> CAST(? AS date)
      LEFT JOIN apartment a ON a.id = occ.apartment_id AND a.retired_at IS NULL
      LEFT JOIN apartment_ownership o ON o.apartment_id = a.id
        AND o.valid_period @> CAST(? AS date)
      WHERE r.valid_period @> CAST(? AS date)
      """;

  private final JdbcTemplate jdbc;

  public ParkingReferenceRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Empty when the household does not exist; otherwise whether it is still open. */
  public Optional<Boolean> householdOpen(UUID householdId) {
    return jdbc.query("SELECT closed_at IS NULL AS open FROM household WHERE id = ?",
        (rs, row) -> rs.getBoolean("open"), householdId).stream().findFirst();
  }

  public boolean occupiesOn(UUID householdId, LocalDate date) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (SELECT 1 FROM household_occupancy
                       WHERE household_id = ? AND valid_period @> CAST(? AS date))
        """, Boolean.class, householdId, date));
  }

  /** Every registration covering {@code month} (a first day), ordered for stable previews. */
  public List<BillableRegistration> billableOn(LocalDate month) {
    return jdbc.query(BILLABLE + " ORDER BY a.code ASC NULLS LAST, v.plate_number ASC, r.id ASC",
        (rs, row) -> map(rs), month, month, month);
  }

  /** The billable row of one registration, empty when it does not cover {@code month}. */
  public Optional<BillableRegistration> billableRegistration(UUID registrationId, LocalDate month) {
    return jdbc.query(BILLABLE + " AND r.id = ?", (rs, row) -> map(rs), month, month, month,
        registrationId).stream().findFirst();
  }

  private BillableRegistration map(java.sql.ResultSet rs) throws java.sql.SQLException {
    return new BillableRegistration(
        rs.getObject("registration_id", UUID.class),
        rs.getObject("household_id", UUID.class),
        rs.getString("plate_number"),
        VehicleType.valueOf(rs.getString("vehicle_type")),
        rs.getObject("apartment_id", UUID.class),
        rs.getString("apartment_code"),
        rs.getObject("owner_person_id", UUID.class));
  }
}
