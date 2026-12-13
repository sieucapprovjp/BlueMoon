package vn.bluemoon.apartment.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.apartment.dto.ApartmentOccupancyResponse;
import vn.bluemoon.apartment.dto.ApartmentOwnershipResponse;
import vn.bluemoon.common.security.CurrentActor;

@Repository
public class ApartmentRelationshipRepository {
  private static final String OWNERSHIP_COLUMNS =
      "id, apartment_id, owner_person_id, lower(valid_period) AS start_date, upper(valid_period) AS end_date";
  private static final String OCCUPANCY_COLUMNS =
      "id, apartment_id, household_id, occupancy_type, lower(valid_period) AS start_date, upper(valid_period) AS end_date";

  private final JdbcTemplate jdbc;
  private final NamedParameterJdbcTemplate namedJdbc;

  public ApartmentRelationshipRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
    this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
  }

  public List<ApartmentOwnershipResponse> ownershipHistory(UUID apartmentId) {
    return jdbc.query("SELECT " + OWNERSHIP_COLUMNS
        + " FROM apartment_ownership WHERE apartment_id = ? ORDER BY lower(valid_period) DESC, id ASC",
        this::ownership, apartmentId);
  }

  public ApartmentOwnershipResponse openOwnership(UUID apartmentId) {
    return jdbc.query("SELECT " + OWNERSHIP_COLUMNS
        + " FROM apartment_ownership WHERE apartment_id = ? AND upper_inf(valid_period)",
        this::ownership, apartmentId).stream().findFirst().orElse(null);
  }

  public UUID ownerOn(UUID apartmentId, LocalDate date) {
    return jdbc.queryForList("""
        SELECT owner_person_id FROM apartment_ownership
        WHERE apartment_id = ? AND valid_period @> CAST(? AS date)
        """, UUID.class, apartmentId, date).stream().findFirst().orElse(null);
  }

  public boolean hasAnyOwnership(UUID apartmentId) {
    return Boolean.TRUE.equals(jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM apartment_ownership WHERE apartment_id = ?)", Boolean.class, apartmentId));
  }

  public ApartmentOwnershipResponse startFirstOwnership(UUID apartmentId, UUID ownerId, LocalDate start, String note) {
    return jdbc.queryForObject("""
        INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period, change_note, created_by)
        VALUES (?, ?, daterange(?, NULL, '[)'), ?, ?)
        RETURNING id, apartment_id, owner_person_id,
          lower(valid_period) AS start_date, upper(valid_period) AS end_date
        """, this::ownership, apartmentId, ownerId, start, note, CurrentActor.accountIdOrNull());
  }

  public ApartmentOwnershipResponse transfer(
      ApartmentOwnershipResponse old, UUID ownerId, LocalDate date, String note) {
    // Separate statements force the closing write before inserting the adjacent period.
    // Both participate in the caller's locked transaction and roll back together.
    jdbc.update("UPDATE apartment_ownership SET valid_period = daterange(lower(valid_period), ?, '[)') WHERE id = ?",
        date, old.id());
    return jdbc.queryForObject("""
        INSERT INTO apartment_ownership (apartment_id, owner_person_id, valid_period, change_note, created_by)
        VALUES (?, ?, daterange(?, NULL, '[)'), ?, ?)
        RETURNING id, apartment_id, owner_person_id,
          lower(valid_period) AS start_date, upper(valid_period) AS end_date
        """, this::ownership, old.apartmentId(), ownerId, date, note, CurrentActor.accountIdOrNull());
  }

  public ApartmentOccupancyResponse occupancy(UUID apartmentId, UUID id) {
    return jdbc.query("SELECT " + OCCUPANCY_COLUMNS
        + " FROM household_occupancy WHERE apartment_id = ? AND id = ?",
        this::occupancy, apartmentId, id).stream().findFirst().orElse(null);
  }

  public ApartmentOccupancyResponse startOccupancy(
      UUID apartmentId, UUID householdId, String type, LocalDate start) {
    return jdbc.queryForObject("""
        INSERT INTO household_occupancy (apartment_id, household_id, occupancy_type, valid_period, created_by)
        VALUES (?, ?, ?, daterange(?, NULL, '[)'), ?)
        RETURNING id, apartment_id, household_id, occupancy_type,
          lower(valid_period) AS start_date, upper(valid_period) AS end_date
        """, this::occupancy, apartmentId, householdId, type, start, CurrentActor.accountIdOrNull());
  }

  public ApartmentOccupancyResponse endOccupancy(UUID id, LocalDate end) {
    return jdbc.queryForObject("""
        UPDATE household_occupancy SET valid_period = daterange(lower(valid_period), ?, '[)')
        WHERE id = ?
        RETURNING id, apartment_id, household_id, occupancy_type,
          lower(valid_period) AS start_date, upper(valid_period) AS end_date
        """, this::occupancy, end, id);
  }

  public List<UUID> matchingApartmentIds(UUID ownerId, UUID householdId, LocalDate date) {
    return jdbc.queryForList("""
        SELECT a.id FROM apartment a
        WHERE (?::uuid IS NULL OR EXISTS (
          SELECT 1 FROM apartment_ownership o WHERE o.apartment_id = a.id
          AND o.owner_person_id = ? AND o.valid_period @> CAST(? AS date)))
        AND (?::uuid IS NULL OR EXISTS (
          SELECT 1 FROM household_occupancy h WHERE h.apartment_id = a.id
          AND h.household_id = ? AND h.valid_period @> CAST(? AS date)))
        """, UUID.class, ownerId, ownerId, date, householdId, householdId, date);
  }

  public List<ApartmentOwnershipResponse> currentOwners(List<UUID> ids, LocalDate date) {
    if (ids.isEmpty()) return List.of();
    return namedJdbc.query("SELECT " + OWNERSHIP_COLUMNS + """
         FROM apartment_ownership
         WHERE apartment_id IN (:ids) AND valid_period @> CAST(:date AS date)
        """, Map.of("ids", ids, "date", date), this::ownership);
  }

  public List<ApartmentOccupancyResponse> currentOccupancies(List<UUID> ids, LocalDate date) {
    if (ids.isEmpty()) return List.of();
    return namedJdbc.query("SELECT " + OCCUPANCY_COLUMNS + """
         FROM household_occupancy
         WHERE apartment_id IN (:ids) AND valid_period @> CAST(:date AS date)
        """, Map.of("ids", ids, "date", date), this::occupancy);
  }

  public boolean hasUnfinishedRelationships(UUID apartmentId, LocalDate date) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (SELECT 1 FROM apartment_ownership
          WHERE apartment_id = ? AND (upper_inf(valid_period) OR upper(valid_period) > ?))
        OR EXISTS (SELECT 1 FROM household_occupancy
          WHERE apartment_id = ? AND (upper_inf(valid_period) OR upper(valid_period) > ?))
        """, Boolean.class, apartmentId, date, apartmentId, date));
  }

  private ApartmentOwnershipResponse ownership(ResultSet rs, int row) throws SQLException {
    return new ApartmentOwnershipResponse(rs.getObject("id", UUID.class),
        rs.getObject("apartment_id", UUID.class), rs.getObject("owner_person_id", UUID.class),
        rs.getObject("start_date", LocalDate.class), rs.getObject("end_date", LocalDate.class));
  }

  private ApartmentOccupancyResponse occupancy(ResultSet rs, int row) throws SQLException {
    return new ApartmentOccupancyResponse(rs.getObject("id", UUID.class),
        rs.getObject("apartment_id", UUID.class), rs.getObject("household_id", UUID.class),
        rs.getString("occupancy_type"), rs.getObject("start_date", LocalDate.class),
        rs.getObject("end_date", LocalDate.class));
  }
}
