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
 * other feature's entity or repository: the covering occupancy is read here and the apartment owner is
 * resolved by date, while the registration stores the household and apartment it was made for.
 */
@Repository
public class ParkingReferenceRepository {
  /** A registration covering a month's first day with the owner of its apartment on that day. */
  public record BillableRegistration(UUID registrationId, UUID vehicleId, UUID householdId, String plateNumber,
      VehicleType vehicleType, UUID apartmentId, String apartmentCode, UUID ownerPersonId) {
    public boolean ownerless() {
      return ownerPersonId == null;
    }
  }

  /** The household occupancy covering a date; {@code end} is null while the occupancy is open. */
  public record Coverage(UUID apartmentId, LocalDate end) {}

  private static final String BILLABLE = """
      SELECT r.id AS registration_id, r.vehicle_id, r.household_id, v.plate_number, v.vehicle_type,
             a.id AS apartment_id, a.code AS apartment_code, o.owner_person_id
      FROM vehicle_registration r
      JOIN vehicle v ON v.id = r.vehicle_id
      JOIN apartment a ON a.id = r.apartment_id
      LEFT JOIN apartment_ownership o ON o.apartment_id = a.id
        AND o.valid_period @> CAST(? AS date)
      WHERE r.valid_period @> CAST(? AS date)
      """;

  private final JdbcTemplate jdbc;

  public ParkingReferenceRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public boolean householdExists(UUID householdId) {
    return Boolean.TRUE.equals(jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM household WHERE id = ?)", Boolean.class, householdId));
  }

  /** The occupancy of the household that covers {@code date}, if any. */
  public Optional<Coverage> occupancyCovering(UUID householdId, LocalDate date) {
    return jdbc.query("""
        SELECT apartment_id, CASE WHEN upper_inf(valid_period) THEN NULL ELSE upper(valid_period) END AS end_date
        FROM household_occupancy WHERE household_id = ? AND valid_period @> CAST(? AS date)
        """, (rs, row) -> new Coverage(rs.getObject("apartment_id", UUID.class),
            rs.getObject("end_date", LocalDate.class)), householdId, date).stream().findFirst();
  }

  /** Every registration covering {@code month} (a first day), ordered for stable previews. */
  public List<BillableRegistration> billableOn(LocalDate month) {
    return jdbc.query(BILLABLE + " ORDER BY a.code ASC, v.plate_number ASC, r.id ASC",
        (rs, row) -> map(rs), month, month);
  }

  /** The billable row of one registration, empty when it does not cover {@code month}. */
  public Optional<BillableRegistration> billableRegistration(UUID registrationId, LocalDate month) {
    return jdbc.query(BILLABLE + " AND r.id = ?", (rs, row) -> map(rs), month, month,
        registrationId).stream().findFirst();
  }

  private BillableRegistration map(java.sql.ResultSet rs) throws java.sql.SQLException {
    return new BillableRegistration(
        rs.getObject("registration_id", UUID.class),
        rs.getObject("vehicle_id", UUID.class),
        rs.getObject("household_id", UUID.class),
        rs.getString("plate_number"),
        VehicleType.valueOf(rs.getString("vehicle_type")),
        rs.getObject("apartment_id", UUID.class),
        rs.getString("apartment_code"),
        rs.getObject("owner_person_id", UUID.class));
  }
}
