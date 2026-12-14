package vn.bluemoon.fee.parking.repository;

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
import vn.bluemoon.fee.parking.VehicleStatus;
import vn.bluemoon.fee.parking.VehicleType;
import vn.bluemoon.fee.parking.dto.VehicleRegistrationResponse;
import vn.bluemoon.fee.parking.dto.VehicleResponse;

@Repository
public class VehicleRepository {
  /** Columns shared by every registration read; {@code :ref} is the reference date, {@code :today} the business date. */
  private static final String REGISTRATION_COLUMNS = """
      r.id AS reg_id, r.household_id, lower(r.valid_period) AS start_date,
      CASE WHEN upper_inf(r.valid_period) THEN NULL ELSE upper(r.valid_period) END AS end_date,
      (r.valid_period @> CAST(:today AS date)) AS covers_today,
      occ.apartment_id, a.code AS apartment_code, hn.full_name AS head_name
      """;

  private static final String REGISTRATION_JOINS = """
      LEFT JOIN household_occupancy occ ON occ.household_id = r.household_id
        AND occ.valid_period @> CAST(:ref AS date)
      LEFT JOIN apartment a ON a.id = occ.apartment_id
      LEFT JOIN LATERAL (
        SELECT p.full_name FROM household_head_term ht JOIN person p ON p.id = ht.person_id
        WHERE ht.household_id = r.household_id AND ht.valid_period @> CAST(:ref AS date)
        LIMIT 1
      ) hn ON TRUE
      """;

  private static final String LATEST = """
      JOIN LATERAL (
        SELECT x.* FROM vehicle_registration x WHERE x.vehicle_id = v.id
        ORDER BY lower(x.valid_period) DESC LIMIT 1
      ) r ON TRUE
      """;

  private static final String SELECT = """
      SELECT v.id, v.plate_number, v.vehicle_type, v.description, v.created_at, v.updated_at,
      """ + REGISTRATION_COLUMNS + """
      FROM vehicle v
      """ + LATEST + REGISTRATION_JOINS;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "plateNumber", "v.plate_number",
      "vehicleType", "v.vehicle_type",
      "startDate", "lower(r.valid_period)",
      "createdAt", "v.created_at");

  public record VehicleFilter(UUID householdId, UUID apartmentId, VehicleType vehicleType,
      VehicleStatus status, LocalDate activeOn, String plate) {}

  public record VehicleRow(UUID id, String plateNumber, VehicleType vehicleType) {}

  public record OpenRegistration(UUID id, LocalDate startDate, boolean open) {}

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public VehicleRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<VehicleResponse> findAll(VehicleFilter filter, LocalDate today, Sort sort, int limit,
      long offset) {
    MapSqlParameterSource params = dates(today, filter.activeOn())
        .addValue("limit", limit).addValue("offset", offset);
    String where = where(filter, params);
    return named.query(SELECT + where + " ORDER BY " + orderBy(sort)
        + " LIMIT :limit OFFSET :offset", params, this::map);
  }

  public long count(VehicleFilter filter, LocalDate today) {
    MapSqlParameterSource params = dates(today, filter.activeOn());
    String where = where(filter, params);
    Long count = named.queryForObject("SELECT count(*) FROM vehicle v " + LATEST
        + REGISTRATION_JOINS + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<VehicleResponse> findById(UUID id, LocalDate today) {
    MapSqlParameterSource params = dates(today, null).addValue("id", id);
    return named.query(SELECT + " WHERE v.id = :id", params, this::map).stream().findFirst();
  }

  public List<VehicleRegistrationResponse> registrations(UUID vehicleId, LocalDate today) {
    MapSqlParameterSource params = dates(today, null).addValue("id", vehicleId);
    return named.query("SELECT " + REGISTRATION_COLUMNS + " FROM vehicle_registration r "
        + REGISTRATION_JOINS + " WHERE r.vehicle_id = :id ORDER BY lower(r.valid_period) DESC, r.id DESC",
        params, (rs, row) -> registration(rs));
  }

  /** Locks the vehicle row of a plate so concurrent registrations of one plate queue. */
  public Optional<VehicleRow> findByPlateForUpdate(String plate) {
    return jdbc.query("SELECT id, plate_number, vehicle_type FROM vehicle WHERE plate_number = ? FOR UPDATE",
        (rs, row) -> new VehicleRow(rs.getObject("id", UUID.class), rs.getString("plate_number"),
            VehicleType.valueOf(rs.getString("vehicle_type"))), plate).stream().findFirst();
  }

  public Optional<VehicleRow> lockById(UUID id) {
    return jdbc.query("SELECT id, plate_number, vehicle_type FROM vehicle WHERE id = ? FOR UPDATE",
        (rs, row) -> new VehicleRow(rs.getObject("id", UUID.class), rs.getString("plate_number"),
            VehicleType.valueOf(rs.getString("vehicle_type"))), id).stream().findFirst();
  }

  public boolean plateUsedByOther(String plate, UUID vehicleId) {
    return Boolean.TRUE.equals(jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM vehicle WHERE plate_number = ? AND id <> ?)", Boolean.class,
        plate, vehicleId));
  }

  public UUID insertVehicle(String plate, VehicleType type, String description, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO vehicle (plate_number, vehicle_type, description, created_by, updated_by)
        VALUES (?, ?, ?, ?, ?) RETURNING id
        """, UUID.class, plate, type.name(), description, actor, actor);
  }

  public void updateVehicle(UUID id, String plate, VehicleType type, String description, UUID actor) {
    jdbc.update("""
        UPDATE vehicle SET plate_number = ?, vehicle_type = ?, description = ?,
          updated_at = CURRENT_TIMESTAMP, updated_by = ?
        WHERE id = ?
        """, plate, type.name(), description, actor, id);
  }

  public UUID insertRegistration(UUID vehicleId, UUID householdId, LocalDate start, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO vehicle_registration (vehicle_id, household_id, valid_period, created_by, updated_by)
        VALUES (?, ?, daterange(?, NULL, '[)'), ?, ?) RETURNING id
        """, UUID.class, vehicleId, householdId, start, actor, actor);
  }

  /** The registration with the latest start, locked; "open" means it has no end date. */
  public Optional<OpenRegistration> lockLatestRegistration(UUID vehicleId) {
    return jdbc.query("""
        SELECT id, lower(valid_period) AS start_date, upper_inf(valid_period) AS open
        FROM vehicle_registration WHERE vehicle_id = ?
        ORDER BY lower(valid_period) DESC LIMIT 1 FOR UPDATE
        """, (rs, row) -> new OpenRegistration(rs.getObject("id", UUID.class),
            rs.getObject("start_date", LocalDate.class), rs.getBoolean("open")), vehicleId)
        .stream().findFirst();
  }

  public void endRegistration(UUID registrationId, LocalDate endDate, UUID actor) {
    jdbc.update("""
        UPDATE vehicle_registration
        SET valid_period = daterange(lower(valid_period), ?, '[)'),
            updated_at = CURRENT_TIMESTAMP, updated_by = ?
        WHERE id = ?
        """, endDate, actor, registrationId);
  }

  public boolean hasParkingCharges(UUID vehicleId) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM parking_charge pc
          JOIN vehicle_registration r ON r.id = pc.vehicle_registration_id
          WHERE r.vehicle_id = ?)
        """, Boolean.class, vehicleId));
  }

  private MapSqlParameterSource dates(LocalDate today, LocalDate activeOn) {
    return new MapSqlParameterSource()
        .addValue("today", today, Types.DATE)
        .addValue("ref", activeOn != null ? activeOn : today, Types.DATE);
  }

  private String where(VehicleFilter filter, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (filter.householdId() != null) {
      where.append(" AND r.household_id = :householdId");
      params.addValue("householdId", filter.householdId());
    }
    if (filter.apartmentId() != null) {
      where.append(" AND occ.apartment_id = :apartmentId");
      params.addValue("apartmentId", filter.apartmentId());
    }
    if (filter.vehicleType() != null) {
      where.append(" AND v.vehicle_type = :type");
      params.addValue("type", filter.vehicleType().name());
    }
    if (filter.status() != null) {
      where.append(filter.status() == VehicleStatus.ACTIVE
          ? " AND r.valid_period @> CAST(:today AS date)"
          : " AND NOT (r.valid_period @> CAST(:today AS date))");
    }
    if (filter.activeOn() != null) {
      where.append(" AND r.valid_period @> CAST(:activeOn AS date)");
      params.addValue("activeOn", filter.activeOn(), Types.DATE);
    }
    if (filter.plate() != null) {
      where.append(" AND position(:plate in v.plate_number) > 0");
      params.addValue("plate", filter.plate());
    }
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "lower(r.valid_period) DESC, v.id ASC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", v.id ASC").toString();
  }

  private VehicleRegistrationResponse registration(ResultSet rs) throws SQLException {
    return new VehicleRegistrationResponse(
        rs.getObject("reg_id", UUID.class),
        rs.getObject("household_id", UUID.class),
        rs.getString("head_name"),
        rs.getObject("apartment_id", UUID.class),
        rs.getString("apartment_code"),
        rs.getObject("start_date", LocalDate.class),
        rs.getObject("end_date", LocalDate.class),
        rs.getBoolean("covers_today") ? VehicleStatus.ACTIVE : VehicleStatus.ENDED);
  }

  private VehicleResponse map(ResultSet rs, int row) throws SQLException {
    VehicleRegistrationResponse registration = registration(rs);
    return new VehicleResponse(
        rs.getObject("id", UUID.class),
        rs.getString("plate_number"),
        VehicleType.valueOf(rs.getString("vehicle_type")),
        rs.getString("description"),
        registration.status(),
        registration,
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
