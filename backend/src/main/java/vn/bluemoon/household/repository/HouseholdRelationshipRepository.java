package vn.bluemoon.household.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.household.dto.HouseholdDetailResponse;
import vn.bluemoon.household.dto.HouseholdHeadTermResponse;
import vn.bluemoon.household.dto.HouseholdMemberResponse;

@Repository
public class HouseholdRelationshipRepository {

  private static final String MEMBERSHIP_COLUMNS =
      "m.id, m.household_id, m.person_id, p.full_name, "
      + "lower(m.valid_period) AS start_date, upper(m.valid_period) AS end_date, m.created_at, "
      + "EXISTS (SELECT 1 FROM household_head_term h "
      + "        WHERE h.household_id = m.household_id AND h.person_id = m.person_id "
      + "          AND h.valid_period && m.valid_period "
      + "          AND upper_inf(h.valid_period)) AS is_current_head";

  private static final String HEAD_TERM_COLUMNS =
      "h.id, h.household_id, h.person_id, p.full_name, "
      + "lower(h.valid_period) AS start_date, upper(h.valid_period) AS end_date, h.created_at";

  private final JdbcTemplate jdbc;
  private final NamedParameterJdbcTemplate namedJdbc;

  public HouseholdRelationshipRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
    this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
  }

  // ---------- membership ----------

  public boolean hasOverlap(UUID personId, LocalDate startDate, LocalDate endDate) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM household_membership
           WHERE person_id = ? AND valid_period && daterange(?, ?, '[)')
        )
        """, Boolean.class, personId, startDate, endDate));
  }

  public void insertOpenMembership(UUID householdId, UUID personId, LocalDate startDate) {
    jdbc.update("""
        INSERT INTO household_membership (household_id, person_id, valid_period)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        """, householdId, personId, startDate);
  }

  public int closeOpenMembership(UUID householdId, UUID personId, LocalDate endDate) {
    return jdbc.update("""
        UPDATE household_membership
           SET valid_period = daterange(lower(valid_period), ?, '[)')
         WHERE household_id = ? AND person_id = ? AND upper_inf(valid_period)
        """, endDate, householdId, personId);
  }

  public HouseholdMemberResponse findOpenMembership(UUID householdId, UUID personId) {
    return jdbc.query("SELECT " + MEMBERSHIP_COLUMNS
            + " FROM household_membership m JOIN person p ON p.id = m.person_id"
            + " WHERE m.household_id = ? AND m.person_id = ? AND upper_inf(m.valid_period)",
        this::member, householdId, personId).stream().findFirst().orElse(null);
  }

  public HouseholdMemberResponse findMembershipById(UUID householdId, UUID memberId) {
    return jdbc.query("SELECT " + MEMBERSHIP_COLUMNS
            + " FROM household_membership m JOIN person p ON p.id = m.person_id"
            + " WHERE m.household_id = ? AND m.id = ?",
        this::member, householdId, memberId).stream().findFirst().orElse(null);
  }

  public List<HouseholdMemberResponse> listMemberships(UUID householdId) {
    return jdbc.query("SELECT " + MEMBERSHIP_COLUMNS
            + " FROM household_membership m JOIN person p ON p.id = m.person_id"
            + " WHERE m.household_id = ?"
            + " ORDER BY lower(m.valid_period) DESC, m.id ASC",
        this::member, householdId);
  }

  public long countOpenMembershipsExcluding(UUID householdId, UUID excludePersonId) {
    Long count = jdbc.queryForObject("""
        SELECT count(*) FROM household_membership
         WHERE household_id = ? AND upper_inf(valid_period) AND person_id <> ?
        """, Long.class, householdId, excludePersonId);
    return count == null ? 0L : count;
  }

  /** Returns true if the person has an open membership in any other household. */
  public UUID findOpenMembershipHouseholdIdExcludingHousehold(UUID personId, UUID excludeHouseholdId) {
    return jdbc.query("""
            SELECT household_id FROM household_membership
             WHERE person_id = ? AND household_id <> ? AND upper_inf(valid_period)
            """,
        rs -> rs.next() ? rs.getObject(1, UUID.class) : null,
        personId, excludeHouseholdId);
  }

  // ---------- head term ----------

  public void insertOpenHeadTerm(UUID householdId, UUID personId, LocalDate startDate) {
    jdbc.update("""
        INSERT INTO household_head_term (household_id, person_id, valid_period)
        VALUES (?, ?, daterange(?, NULL, '[)'))
        """, householdId, personId, startDate);
  }

  public int closeOpenHeadTermAt(UUID householdId, LocalDate endDate) {
    return jdbc.update("""
        UPDATE household_head_term
           SET valid_period = daterange(lower(valid_period), ?, '[)')
         WHERE household_id = ? AND upper_inf(valid_period)
        """, endDate, householdId);
  }

  public HouseholdHeadTermResponse findOpenHeadTerm(UUID householdId) {
    return jdbc.query("SELECT " + HEAD_TERM_COLUMNS
            + " FROM household_head_term h JOIN person p ON p.id = h.person_id"
            + " WHERE h.household_id = ? AND upper_inf(h.valid_period)",
        this::headTerm, householdId).stream().findFirst().orElse(null);
  }

  public List<HouseholdHeadTermResponse> listHeadTerms(UUID householdId) {
    return jdbc.query("SELECT " + HEAD_TERM_COLUMNS
            + " FROM household_head_term h JOIN person p ON p.id = h.person_id"
            + " WHERE h.household_id = ?"
            + " ORDER BY lower(h.valid_period) DESC, h.id ASC",
        this::headTerm, householdId);
  }

  // ---------- occupancy (read-only, cho current head + current occupancy) ----------

  public HouseholdDetailResponse.OccupancySummary findCurrentOccupancy(UUID householdId, LocalDate date) {
    return jdbc.query("""
            SELECT o.id, o.apartment_id, a.code, o.occupancy_type,
                   lower(o.valid_period) AS start_date
              FROM household_occupancy o JOIN apartment a ON a.id = o.apartment_id
             WHERE o.household_id = ? AND o.valid_period @> CAST(? AS date)
            """,
        (rs, row) -> new HouseholdDetailResponse.OccupancySummary(
            rs.getObject("id", UUID.class),
            rs.getObject("apartment_id", UUID.class),
            rs.getString("code"),
            rs.getString("occupancy_type"),
            rs.getObject("start_date", LocalDate.class)),
        householdId, date).stream().findFirst().orElse(null);
  }

  /** Returns true if the household has any occupancy open on or after `date`. */
  public boolean hasOccupancyOpenOrFuture(UUID householdId, LocalDate date) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM household_occupancy
           WHERE household_id = ? AND (upper_inf(valid_period) OR upper(valid_period) > ?)
        )
        """, Boolean.class, householdId, date));
  }

  /** Returns true if the person is a current head of any household whose occupancy covers `date`. */
  public boolean hasAnyOpenMembershipOrOccupancyAfter(UUID householdId, LocalDate date) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM household_membership
           WHERE household_id = ? AND (upper_inf(valid_period) OR upper(valid_period) > ?)
        ) OR EXISTS (
          SELECT 1 FROM household_head_term
           WHERE household_id = ? AND (upper_inf(valid_period) OR upper(valid_period) > ?)
        ) OR EXISTS (
          SELECT 1 FROM household_occupancy
           WHERE household_id = ? AND (upper_inf(valid_period) OR upper(valid_period) > ?)
        )
        """, Boolean.class,
        householdId, date, householdId, date, householdId, date));
  }

    /** Paginated memberships with status/date filters. */
  public List<HouseholdMemberResponse> listMembershipsPaginated(
      UUID householdId, String status, UUID personId,
      LocalDate dateFrom, LocalDate dateTo, int offset, int limit) {
    StringBuilder sql = new StringBuilder("SELECT ").append(MEMBERSHIP_COLUMNS)
        .append(" FROM household_membership m JOIN person p ON p.id = m.person_id")
        .append(" WHERE m.household_id = ?");
    List<Object> args = new java.util.ArrayList<>();
    args.add(householdId);

    if ("ACTIVE".equalsIgnoreCase(status)) {
      sql.append(" AND upper_inf(m.valid_period)");
    } else if ("ENDED".equalsIgnoreCase(status)) {
      sql.append(" AND NOT upper_inf(m.valid_period)");
    } else if (status != null && !status.isBlank()) {
      throw new vn.bluemoon.household.service.HouseholdValidationException(
          "Unsupported status filter: " + status);
    }
    if (personId != null) {
      sql.append(" AND m.person_id = ?");
      args.add(personId);
    }
    if (dateFrom != null) {
      sql.append(" AND (upper_inf(m.valid_period) OR upper(m.valid_period) > ?)");
      args.add(dateFrom);
    }
    if (dateTo != null) {
      sql.append(" AND lower(m.valid_period) < ?");
      args.add(dateTo);
    }
    sql.append(" ORDER BY lower(m.valid_period) DESC, m.id ASC LIMIT ? OFFSET ?");
    args.add(limit);
    args.add(offset);

    return jdbc.query(sql.toString(), this::member, args.toArray());
  }

  /** Count for pagination. Same filters as listMembershipsPaginated. */
  public long countMemberships(
      UUID householdId, String status, UUID personId,
      LocalDate dateFrom, LocalDate dateTo) {
    StringBuilder sql = new StringBuilder(
        "SELECT count(*) FROM household_membership m WHERE m.household_id = ?");
    List<Object> args = new java.util.ArrayList<>();
    args.add(householdId);

    if ("ACTIVE".equalsIgnoreCase(status)) {
      sql.append(" AND upper_inf(m.valid_period)");
    } else if ("ENDED".equalsIgnoreCase(status)) {
      sql.append(" AND NOT upper_inf(m.valid_period)");
    } else if (status != null && !status.isBlank()) {
      throw new vn.bluemoon.household.service.HouseholdValidationException(
          "Unsupported status filter: " + status);
    }
    if (personId != null) {
      sql.append(" AND m.person_id = ?");
      args.add(personId);
    }
    if (dateFrom != null) {
      sql.append(" AND (upper_inf(m.valid_period) OR upper(m.valid_period) > ?)");
      args.add(dateFrom);
    }
    if (dateTo != null) {
      sql.append(" AND lower(m.valid_period) < ?");
      args.add(dateTo);
    }
    Long count = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
    return count == null ? 0L : count;
  }

  private HouseholdMemberResponse member(ResultSet rs, int row) throws SQLException {
    return new HouseholdMemberResponse(
        rs.getObject("id", UUID.class),
        rs.getObject("household_id", UUID.class),
        rs.getObject("person_id", UUID.class),
        rs.getString("full_name"),
        rs.getBoolean("is_current_head"),
        rs.getObject("start_date", LocalDate.class),
        rs.getObject("end_date", LocalDate.class),
        rs.getObject("created_at", java.time.OffsetDateTime.class).toInstant());
  }

  private HouseholdHeadTermResponse headTerm(ResultSet rs, int row) throws SQLException {
    return new HouseholdHeadTermResponse(
        rs.getObject("id", UUID.class),
        rs.getObject("household_id", UUID.class),
        rs.getObject("person_id", UUID.class),
        rs.getString("full_name"),
        rs.getObject("start_date", LocalDate.class),
        rs.getObject("end_date", LocalDate.class),
        rs.getObject("created_at", java.time.OffsetDateTime.class).toInstant());
  }
}