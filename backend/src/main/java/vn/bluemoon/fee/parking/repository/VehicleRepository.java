package vn.bluemoon.fee.parking.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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

@Repository
public class VehicleRepository {
  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "plateNumber", "v.plate_number",
      "vehicleType", "v.vehicle_type",
      "createdAt", "v.created_at");

  public record VehicleFilter(UUID householdId, UUID apartmentId, VehicleType vehicleType,
      LocalDate activeOn) {}

  public record VehicleRow(UUID id, String plateNumber, VehicleType vehicleType, java.time.Instant createdAt,
      java.time.Instant updatedAt) {}

  /** The registration with the latest start; {@code open} means it has no end date. */
  public record LatestRegistration(UUID id, LocalDate startDate, LocalDate effectiveTo, boolean open) {}

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public VehicleRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<VehicleRow> findAll(VehicleFilter filter, Sort sort, int limit, long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit).addValue("offset", offset);
    String where = where(filter, params);
    return named.query("SELECT v.id, v.plate_number, v.vehicle_type, v.created_at, v.updated_at FROM vehicle v"
        + where + " ORDER BY " + orderBy(sort) + " LIMIT :limit OFFSET :offset", params, this::row);
  }

  public long count(VehicleFilter filter) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(filter, params);
    Long count = named.queryForObject("SELECT count(*) FROM vehicle v" + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<VehicleRow> findById(UUID id) {
    return jdbc.query("SELECT id, plate_number, vehicle_type, created_at, updated_at FROM vehicle WHERE id = ?",
        (rs, i) -> row(rs, i), id).stream().findFirst();
  }

  public Optional<VehicleRow> lockById(UUID id) {
    return jdbc.query("""
        SELECT id, plate_number, vehicle_type, created_at, updated_at FROM vehicle WHERE id = ? FOR UPDATE
        """, (rs, i) -> row(rs, i), id).stream().findFirst();
  }

  /** Registrations of the given vehicles, newest first; {@code today} decides ACTIVE versus ENDED. */
  public Map<UUID, List<VehicleRegistrationResponse>> registrations(List<UUID> vehicleIds, LocalDate today) {
    Map<UUID, List<VehicleRegistrationResponse>> byVehicle = new LinkedHashMap<>();
    if (vehicleIds.isEmpty()) return byVehicle;
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("ids", vehicleIds).addValue("today", today, Types.DATE);
    named.query("""
        SELECT r.vehicle_id, r.id, r.household_id, r.apartment_id, a.code AS apartment_code,
               lower(r.valid_period) AS start_date,
               CASE WHEN upper_inf(r.valid_period) THEN NULL ELSE upper(r.valid_period) END AS effective_to,
               (NOT upper_inf(r.valid_period) AND upper(r.valid_period) <= CAST(:today AS date)) AS ended
        FROM vehicle_registration r JOIN apartment a ON a.id = r.apartment_id
        WHERE r.vehicle_id IN (:ids)
        ORDER BY lower(r.valid_period) DESC, r.id DESC
        """, params, rs -> {
          byVehicle.computeIfAbsent(rs.getObject("vehicle_id", UUID.class), k -> new ArrayList<>())
              .add(new VehicleRegistrationResponse(
                  rs.getObject("id", UUID.class),
                  rs.getObject("household_id", UUID.class),
                  rs.getObject("apartment_id", UUID.class),
                  rs.getString("apartment_code"),
                  rs.getObject("start_date", LocalDate.class),
                  rs.getObject("effective_to", LocalDate.class),
                  rs.getBoolean("ended") ? VehicleStatus.ENDED : VehicleStatus.ACTIVE));
        });
    return byVehicle;
  }

  /** Serializes concurrent registrations and edits of one plate for the rest of the transaction. */
  public void lockPlate(String plate) {
    jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", rs -> { }, "vehicle-plate:" + plate);
  }

  /** True when another vehicle with the plate has a registration overlapping the period. */
  public boolean plateOverlaps(String plate, LocalDate start, LocalDate end, UUID exceptVehicleId) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM vehicle v JOIN vehicle_registration r ON r.vehicle_id = v.id
          WHERE v.plate_number = ? AND (CAST(? AS uuid) IS NULL OR v.id <> CAST(? AS uuid))
            AND r.valid_period && daterange(?, ?, '[)'))
        """, Boolean.class, plate, exceptVehicleId, exceptVehicleId, start, end));
  }

  public UUID insertVehicle(String plate, VehicleType type, boolean registered, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO vehicle (plate_number, vehicle_type, is_registered, created_by, updated_by)
        VALUES (?, ?, ?, ?, ?) RETURNING id
        """, UUID.class, plate, type.name(), registered, actor, actor);
  }

  public void updateVehicle(UUID id, String plate, VehicleType type, UUID actor) {
    jdbc.update("""
        UPDATE vehicle SET plate_number = ?, vehicle_type = ?, updated_at = CURRENT_TIMESTAMP, updated_by = ?
        WHERE id = ?
        """, plate, type.name(), actor, id);
  }

  public UUID insertRegistration(UUID vehicleId, UUID householdId, UUID apartmentId, LocalDate start,
      LocalDate end, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO vehicle_registration (vehicle_id, household_id, apartment_id, valid_period, created_by, updated_by)
        VALUES (?, ?, ?, daterange(?, ?, '[)'), ?, ?) RETURNING id
        """, UUID.class, vehicleId, householdId, apartmentId, start, end, actor, actor);
  }

  public Optional<LatestRegistration> lockLatestRegistration(UUID vehicleId) {
    return jdbc.query("""
        SELECT id, lower(valid_period) AS start_date,
               CASE WHEN upper_inf(valid_period) THEN NULL ELSE upper(valid_period) END AS effective_to,
               upper_inf(valid_period) AS open
        FROM vehicle_registration WHERE vehicle_id = ?
        ORDER BY lower(valid_period) DESC LIMIT 1 FOR UPDATE
        """, (rs, i) -> new LatestRegistration(rs.getObject("id", UUID.class),
            rs.getObject("start_date", LocalDate.class), rs.getObject("effective_to", LocalDate.class),
            rs.getBoolean("open")), vehicleId).stream().findFirst();
  }

  public void endRegistration(UUID vehicleId, UUID registrationId, LocalDate effectiveTo, UUID actor) {
    jdbc.update("""
        UPDATE vehicle_registration
        SET valid_period = daterange(lower(valid_period), ?, '[)'), updated_at = CURRENT_TIMESTAMP, updated_by = ?
        WHERE id = ?
        """, effectiveTo, actor, registrationId);
    jdbc.update("UPDATE vehicle SET is_registered = false, updated_at = CURRENT_TIMESTAMP, updated_by = ? WHERE id = ?",
        actor, vehicleId);
  }

  private String where(VehicleFilter filter, MapSqlParameterSource params) {
    StringBuilder reg = new StringBuilder();
    if (filter.householdId() != null) {
      reg.append(" AND r.household_id = :householdId");
      params.addValue("householdId", filter.householdId());
    }
    if (filter.apartmentId() != null) {
      reg.append(" AND r.apartment_id = :apartmentId");
      params.addValue("apartmentId", filter.apartmentId());
    }
    if (filter.activeOn() != null) {
      reg.append(" AND r.valid_period @> CAST(:activeOn AS date)");
      params.addValue("activeOn", filter.activeOn(), Types.DATE);
    }
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (!reg.isEmpty()) {
      where.append(" AND EXISTS (SELECT 1 FROM vehicle_registration r WHERE r.vehicle_id = v.id")
          .append(reg).append(")");
    }
    if (filter.vehicleType() != null) {
      where.append(" AND v.vehicle_type = :type");
      params.addValue("type", filter.vehicleType().name());
    }
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "v.created_at DESC, v.id ASC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", v.id ASC").toString();
  }

  private VehicleRow row(ResultSet rs, int i) throws SQLException {
    return new VehicleRow(rs.getObject("id", UUID.class), rs.getString("plate_number"),
        VehicleType.valueOf(rs.getString("vehicle_type")),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
