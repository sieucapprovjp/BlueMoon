package vn.bluemoon.household.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.household.dto.HouseholdFilter;
import vn.bluemoon.household.dto.HouseholdHeadSummary;
import vn.bluemoon.household.dto.HouseholdHeadTermResponse;
import vn.bluemoon.household.dto.HouseholdMemberFilter;
import vn.bluemoon.household.dto.HouseholdMemberResponse;
import vn.bluemoon.household.dto.HouseholdOccupancySummary;
import vn.bluemoon.household.dto.HouseholdResponse;

/**
 * Plain SQL over the V2 household tables (C3). PostgreSQL owns UUIDv7 ids, daterange periods and the
 * temporal constraints; this class never returns database messages. Locks are taken by the service.
 */
@Repository
public class HouseholdRepository {
  public record PersonRef(UUID id, boolean archived, boolean hasEmail, boolean hasNationalId) {}

  public record MembershipRow(UUID id, UUID householdId, UUID personId, LocalDate startDate, LocalDate endDate) {}

  public record HeadTermRow(UUID id, UUID personId, LocalDate startDate) {}

  private static final String HOUSEHOLD_FROM = """
      FROM household h
      LEFT JOIN household_head_term ht ON ht.household_id = h.id AND ht.valid_period @> CAST(:today AS date)
      LEFT JOIN person hp ON hp.id = ht.person_id
      LEFT JOIN household_occupancy occ ON occ.household_id = h.id AND occ.valid_period @> CAST(:today AS date)
      LEFT JOIN apartment a ON a.id = occ.apartment_id
      """;

  private static final String MEMBER_SELECT = """
      SELECT m.id, m.household_id, m.person_id, p.full_name, p.national_id, lower(m.valid_period) AS start_date,
             upper(m.valid_period) AS end_date, m.created_at,
             EXISTS (SELECT 1 FROM household_head_term t WHERE t.household_id = m.household_id
                     AND t.person_id = m.person_id AND t.valid_period @> CAST(:today AS date)) AS is_head
      FROM household_membership m JOIN person p ON p.id = m.person_id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  public HouseholdRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

  // ---- locks and lookups -------------------------------------------------------------------------

  /** Locks the household row (non-key update lock) and returns whether it is still open; empty if absent. */
  public Optional<Boolean> lockHousehold(UUID id) {
    return jdbc.queryForList("SELECT closed_at IS NULL FROM household WHERE id = :id FOR NO KEY UPDATE",
        new MapSqlParameterSource("id", id), Boolean.class).stream().findFirst();
  }

  public List<PersonRef> lockPeople(Collection<UUID> ids) {
    return jdbc.query("""
        SELECT id, archived_at IS NOT NULL AS archived, email IS NOT NULL AS has_email,
               national_id IS NOT NULL AS has_national_id
        FROM person WHERE id IN (:ids) ORDER BY id FOR SHARE
        """, new MapSqlParameterSource("ids", ids), (rs, row) -> new PersonRef(rs.getObject("id", UUID.class),
        rs.getBoolean("archived"), rs.getBoolean("has_email"), rs.getBoolean("has_national_id")));
  }

  public Optional<MembershipRow> lockMembership(UUID householdId, UUID membershipId) {
    return jdbc.query("""
        SELECT id, household_id, person_id, lower(valid_period) AS start_date, upper(valid_period) AS end_date
        FROM household_membership WHERE id = :id AND household_id = :household FOR UPDATE
        """, new MapSqlParameterSource("id", membershipId).addValue("household", householdId),
        (rs, row) -> membership(rs)).stream().findFirst();
  }

  /** The person's open membership (any household), locked; at most one exists by the V2 constraint. */
  public Optional<MembershipRow> lockOpenMembership(UUID personId) {
    return jdbc.query("""
        SELECT id, household_id, person_id, lower(valid_period) AS start_date, upper(valid_period) AS end_date
        FROM household_membership WHERE person_id = :person AND upper_inf(valid_period) FOR UPDATE
        """, new MapSqlParameterSource("person", personId), (rs, row) -> membership(rs)).stream().findFirst();
  }

  public Optional<HeadTermRow> lockOpenHeadTerm(UUID householdId) {
    return jdbc.query("""
        SELECT id, person_id, lower(valid_period) AS start_date FROM household_head_term
        WHERE household_id = :household AND upper_inf(valid_period) FOR UPDATE
        """, new MapSqlParameterSource("household", householdId),
        (rs, row) -> new HeadTermRow(rs.getObject("id", UUID.class), rs.getObject("person_id", UUID.class),
            rs.getObject("start_date", LocalDate.class))).stream().findFirst();
  }

  public int countOtherOpenMemberships(UUID householdId, UUID excludedMembershipId) {
    return jdbc.queryForObject("""
        SELECT count(*) FROM household_membership
        WHERE household_id = :household AND id <> :excluded AND upper_inf(valid_period)
        """, new MapSqlParameterSource("household", householdId).addValue("excluded", excludedMembershipId),
        Integer.class);
  }

  /** True when an occupancy is open or extends past the date (such a household may not lose its head). */
  public boolean hasOccupancyOpenOrAfter(UUID householdId, LocalDate date) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (SELECT 1 FROM household_occupancy WHERE household_id = :household
                       AND (upper_inf(valid_period) OR upper(valid_period) > CAST(:date AS date)))
        """, new MapSqlParameterSource("household", householdId).addValue("date", date), Boolean.class));
  }

  public boolean hasRelationshipOpenOrAfter(UUID householdId, LocalDate date) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (SELECT 1 FROM household_membership WHERE household_id = :household
                       AND (upper_inf(valid_period) OR upper(valid_period) > CAST(:date AS date)))
            OR EXISTS (SELECT 1 FROM household_head_term WHERE household_id = :household
                       AND (upper_inf(valid_period) OR upper(valid_period) > CAST(:date AS date)))
            OR EXISTS (SELECT 1 FROM household_occupancy WHERE household_id = :household
                       AND (upper_inf(valid_period) OR upper(valid_period) > CAST(:date AS date)))
        """, new MapSqlParameterSource("household", householdId).addValue("date", date), Boolean.class));
  }

  public boolean membershipCoversFrom(UUID householdId, UUID personId, LocalDate from) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (SELECT 1 FROM household_membership WHERE household_id = :household AND person_id = :person
                       AND valid_period @> daterange(CAST(:from AS date), NULL, '[)'))
        """, new MapSqlParameterSource("household", householdId).addValue("person", personId)
        .addValue("from", from), Boolean.class));
  }

  // ---- writes ------------------------------------------------------------------------------------

  public UUID insertHousehold(UUID actor) {
    return jdbc.queryForObject("INSERT INTO household (created_by, updated_by) VALUES (:actor, :actor) RETURNING id",
        new MapSqlParameterSource("actor", actor), UUID.class);
  }

  public UUID insertMembership(UUID householdId, UUID personId, LocalDate start, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO household_membership (household_id, person_id, valid_period, created_by)
        VALUES (:household, :person, daterange(CAST(:start AS date), NULL, '[)'), :actor) RETURNING id
        """, new MapSqlParameterSource("household", householdId).addValue("person", personId)
        .addValue("start", start).addValue("actor", actor), UUID.class);
  }

  public UUID insertHeadTerm(UUID householdId, UUID personId, LocalDate start, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO household_head_term (household_id, person_id, valid_period, created_by)
        VALUES (:household, :person, daterange(CAST(:start AS date), NULL, '[)'), :actor) RETURNING id
        """, new MapSqlParameterSource("household", householdId).addValue("person", personId)
        .addValue("start", start).addValue("actor", actor), UUID.class);
  }

  public void endMembership(UUID membershipId, LocalDate end) {
    jdbc.update("""
        UPDATE household_membership SET valid_period = daterange(lower(valid_period), CAST(:end AS date), '[)')
        WHERE id = :id
        """, new MapSqlParameterSource("id", membershipId).addValue("end", end));
  }

  public void endHeadTerm(UUID headTermId, LocalDate end) {
    jdbc.update("""
        UPDATE household_head_term SET valid_period = daterange(lower(valid_period), CAST(:end AS date), '[)')
        WHERE id = :id
        """, new MapSqlParameterSource("id", headTermId).addValue("end", end));
  }

  public void closeHousehold(UUID householdId, String reason, UUID actor) {
    jdbc.update("""
        UPDATE household SET closed_at = statement_timestamp(), close_reason = :reason,
               updated_at = statement_timestamp(), updated_by = :actor WHERE id = :id
        """, new MapSqlParameterSource("id", householdId).addValue("reason", reason).addValue("actor", actor));
  }

  public void touchHousehold(UUID householdId, UUID actor) {
    jdbc.update("UPDATE household SET updated_at = statement_timestamp(), updated_by = :actor WHERE id = :id",
        new MapSqlParameterSource("id", householdId).addValue("actor", actor));
  }

  // ---- reads -------------------------------------------------------------------------------------

  public Optional<HouseholdResponse> findHousehold(UUID id, LocalDate today) {
    return jdbc.query(householdSelect() + HOUSEHOLD_FROM + " WHERE h.id = :id",
        new MapSqlParameterSource("id", id).addValue("today", today), (rs, row) -> household(rs)).stream()
        .findFirst();
  }

  public long countHouseholds(HouseholdFilter filter, LocalDate today) {
    var params = new MapSqlParameterSource("today", today);
    return jdbc.queryForObject("SELECT count(*) " + HOUSEHOLD_FROM + householdWhere(filter, params), params,
        Long.class);
  }

  public List<HouseholdResponse> listHouseholds(HouseholdFilter filter, LocalDate today) {
    var params = new MapSqlParameterSource("today", today).addValue("limit", filter.size())
        .addValue("offset", filter.offset());
    return jdbc.query(householdSelect() + HOUSEHOLD_FROM + householdWhere(filter, params)
        + " ORDER BY " + filter.orderBy() + " LIMIT :limit OFFSET :offset", params, (rs, row) -> household(rs));
  }

  public List<HouseholdMemberResponse> currentMembers(UUID householdId, LocalDate today) {
    return jdbc.query(MEMBER_SELECT + " WHERE m.household_id = :household AND m.valid_period @> CAST(:today AS date)"
        + " ORDER BY lower(m.valid_period) ASC, m.id ASC",
        new MapSqlParameterSource("household", householdId).addValue("today", today), (rs, row) -> member(rs));
  }

  public Optional<HouseholdMemberResponse> findMember(UUID membershipId, LocalDate today) {
    return jdbc.query(MEMBER_SELECT + " WHERE m.id = :id",
        new MapSqlParameterSource("id", membershipId).addValue("today", today), (rs, row) -> member(rs))
        .stream().findFirst();
  }

  public long countMembers(UUID householdId, HouseholdMemberFilter filter) {
    var params = new MapSqlParameterSource("household", householdId);
    return jdbc.queryForObject("SELECT count(*) FROM household_membership m" + memberWhere(filter, params),
        params, Long.class);
  }

  public List<HouseholdMemberResponse> listMembers(UUID householdId, HouseholdMemberFilter filter, LocalDate today) {
    var params = new MapSqlParameterSource("household", householdId).addValue("today", today)
        .addValue("limit", filter.size()).addValue("offset", filter.offset());
    return jdbc.query(MEMBER_SELECT + memberWhere(filter, params)
        + " ORDER BY " + filter.orderBy() + " LIMIT :limit OFFSET :offset", params, (rs, row) -> member(rs));
  }

  public List<HouseholdHeadTermResponse> headHistory(UUID householdId) {
    return jdbc.query(headTermSelect() + " WHERE t.household_id = :household"
        + " ORDER BY lower(t.valid_period) DESC, t.id ASC",
        new MapSqlParameterSource("household", householdId), (rs, row) -> headTerm(rs));
  }

  public Optional<HouseholdHeadTermResponse> findHeadTerm(UUID id) {
    return jdbc.query(headTermSelect() + " WHERE t.id = :id", new MapSqlParameterSource("id", id),
        (rs, row) -> headTerm(rs)).stream().findFirst();
  }

  // ---- mapping -----------------------------------------------------------------------------------

  private static String householdSelect() {
    return """
        SELECT h.id, h.closed_at, h.close_reason, h.created_at, h.updated_at,
               ht.id AS head_term_id, ht.person_id AS head_person_id, hp.full_name AS head_name,
               lower(ht.valid_period) AS head_start,
               occ.id AS occupancy_id, occ.apartment_id, a.code AS apartment_code, occ.occupancy_type,
               lower(occ.valid_period) AS occupancy_start,
               (SELECT count(*) FROM household_membership m WHERE m.household_id = h.id
                  AND m.valid_period @> CAST(:today AS date)) AS active_member_count
        """;
  }

  private static String headTermSelect() {
    return """
        SELECT t.id, t.household_id, t.person_id, p.full_name, lower(t.valid_period) AS start_date,
               upper(t.valid_period) AS end_date, t.created_at
        FROM household_head_term t JOIN person p ON p.id = t.person_id
        """;
  }

  private String householdWhere(HouseholdFilter filter, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE true");
    if ("ACTIVE".equals(filter.status())) where.append(" AND h.closed_at IS NULL");
    if ("CLOSED".equals(filter.status())) where.append(" AND h.closed_at IS NOT NULL");
    if (filter.apartmentId() != null) {
      where.append(" AND occ.apartment_id = :apartment");
      params.addValue("apartment", filter.apartmentId());
    }
    if (filter.headPersonId() != null) {
      where.append(" AND ht.person_id = :headPerson");
      params.addValue("headPerson", filter.headPersonId());
    }
    if (filter.memberPersonId() != null) {
      where.append(" AND EXISTS (SELECT 1 FROM household_membership mm WHERE mm.household_id = h.id"
          + " AND mm.person_id = :memberPerson AND mm.valid_period @> CAST(:today AS date))");
      params.addValue("memberPerson", filter.memberPersonId());
    }
    if (filter.q() != null && !filter.q().isBlank()) {
      String name = vn.bluemoon.person.service.SearchNameNormalizer.normalize(filter.q());
      where.append(" AND (hp.search_name LIKE :name ESCAPE '\\' OR upper(a.code) LIKE :code ESCAPE '\\')");
      params.addValue("name", "%" + escapeLike(name == null ? "" : name) + "%");
      params.addValue("code", "%" + escapeLike(filter.q().trim().toUpperCase(java.util.Locale.ROOT)) + "%");
    }
    return where.toString();
  }

  private String memberWhere(HouseholdMemberFilter filter, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE m.household_id = :household");
    if ("ACTIVE".equals(filter.status())) where.append(" AND upper_inf(m.valid_period)");
    if ("ENDED".equals(filter.status())) where.append(" AND NOT upper_inf(m.valid_period)");
    if (filter.personId() != null) {
      where.append(" AND m.person_id = :person");
      params.addValue("person", filter.personId());
    }
    if (filter.dateFrom() != null || filter.dateTo() != null) {
      where.append(" AND m.valid_period && daterange(CAST(:dateFrom AS date), CAST(:dateTo AS date), '[)')");
      params.addValue("dateFrom", filter.dateFrom()).addValue("dateTo", filter.dateTo());
    }
    return where.toString();
  }

  private static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  private MembershipRow membership(ResultSet rs) throws SQLException {
    return new MembershipRow(rs.getObject("id", UUID.class), rs.getObject("household_id", UUID.class),
        rs.getObject("person_id", UUID.class), rs.getObject("start_date", LocalDate.class),
        rs.getObject("end_date", LocalDate.class));
  }

  private HouseholdResponse household(ResultSet rs) throws SQLException {
    UUID termId = rs.getObject("head_term_id", UUID.class);
    UUID occupancyId = rs.getObject("occupancy_id", UUID.class);
    Instant closedAt = instant(rs, "closed_at");
    return new HouseholdResponse(rs.getObject("id", UUID.class), closedAt == null ? "ACTIVE" : "CLOSED",
        termId == null ? null : new HouseholdHeadSummary(termId, rs.getObject("head_person_id", UUID.class),
            rs.getString("head_name"), rs.getObject("head_start", LocalDate.class)),
        occupancyId == null ? null : new HouseholdOccupancySummary(occupancyId,
            rs.getObject("apartment_id", UUID.class), rs.getString("apartment_code"),
            rs.getString("occupancy_type"), rs.getObject("occupancy_start", LocalDate.class)),
        rs.getInt("active_member_count"), closedAt, rs.getString("close_reason"), instant(rs, "created_at"),
        instant(rs, "updated_at"));
  }

  private HouseholdMemberResponse member(ResultSet rs) throws SQLException {
    return new HouseholdMemberResponse(rs.getObject("id", UUID.class), rs.getObject("household_id", UUID.class),
        rs.getObject("person_id", UUID.class), rs.getString("full_name"), rs.getString("national_id"),
        rs.getBoolean("is_head"), rs.getObject("start_date", LocalDate.class),
        rs.getObject("end_date", LocalDate.class), instant(rs, "created_at"));
  }

  private HouseholdHeadTermResponse headTerm(ResultSet rs) throws SQLException {
    return new HouseholdHeadTermResponse(rs.getObject("id", UUID.class), rs.getObject("household_id", UUID.class),
        rs.getObject("person_id", UUID.class), rs.getString("full_name"),
        rs.getObject("start_date", LocalDate.class), rs.getObject("end_date", LocalDate.class),
        instant(rs, "created_at"));
  }

  private Instant instant(ResultSet rs, String column) throws SQLException {
    OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
    return value == null ? null : value.toInstant();
  }
}
