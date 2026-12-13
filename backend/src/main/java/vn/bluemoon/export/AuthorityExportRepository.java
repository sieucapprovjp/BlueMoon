package vn.bluemoon.export;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Read-only joins over the population tables for the authority export (FR-RES-007, ADR-013). */
@Repository
public class AuthorityExportRepository {
  private static final String PERSON_COLUMNS = "p.full_name, p.gender, p.national_id, p.phone";
  private final NamedParameterJdbcTemplate jdbc;

  public AuthorityExportRepository(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** People living in the building on a date: household members plus temporary residents. */
  public List<List<String>> residents(LocalDate asOf, int limit) {
    String sql = """
        SELECT * FROM (
          SELECT 'PERMANENT' AS residency_type, %s, a.code AS apartment_code, hm.household_id,
            EXISTS (SELECT 1 FROM household_head_term t WHERE t.household_id = hm.household_id
              AND t.person_id = hm.person_id AND t.valid_period @> CAST(:asOf AS date)) AS is_head,
            CASE WHEN EXISTS (SELECT 1 FROM temporary_absence ab WHERE ab.household_id = hm.household_id
              AND ab.person_id = hm.person_id AND ab.status <> 'CANCELLED'
              AND ab.effective_period @> CAST(:asOf AS date))
              THEN 'TEMPORARILY_ABSENT' ELSE 'PRESENT' END AS presence,
            lower(hm.valid_period) AS since, CAST(NULL AS date) AS until_date
          FROM household_membership hm
          JOIN person p ON p.id = hm.person_id
          LEFT JOIN household_occupancy o ON o.household_id = hm.household_id
            AND o.valid_period @> CAST(:asOf AS date)
          LEFT JOIN apartment a ON a.id = o.apartment_id
          WHERE hm.valid_period @> CAST(:asOf AS date)
          UNION ALL
          SELECT 'TEMPORARY_RESIDENT', %s, a.code, tr.household_id, false, 'PRESENT',
            tr.start_date, COALESCE(tr.actual_end_date, tr.expected_end_date)
          FROM temporary_residence tr
          JOIN person p ON p.id = tr.person_id
          JOIN apartment a ON a.id = tr.apartment_id
          WHERE tr.status <> 'CANCELLED' AND tr.effective_period @> CAST(:asOf AS date)
        ) r
        ORDER BY apartment_code NULLS LAST, residency_type, full_name, household_id
        LIMIT :limit
        """.formatted(PERSON_COLUMNS, PERSON_COLUMNS);
    var params = new MapSqlParameterSource("asOf", asOf).addValue("limit", limit);
    return jdbc.query(sql, params, (rs, row) -> List.of(
        text(rs.getString("residency_type")), text(rs.getString("full_name")),
        text(rs.getString("gender")), text(rs.getString("national_id")), text(rs.getString("phone")),
        text(rs.getString("apartment_code")), text(rs.getString("household_id")),
        String.valueOf(rs.getBoolean("is_head")), text(rs.getString("presence")),
        text(rs.getString("since")), text(rs.getString("until_date"))));
  }

  /** One row per temporary absence ({@code residence=false}) or temporary residence. */
  public List<List<String>> temporaryRecords(boolean residence, UUID personId, UUID householdId,
      String status, LocalDate dateFrom, LocalDate dateTo, int limit) {
    String table = residence ? "temporary_residence" : "temporary_absence";
    String place = residence ? "r.previous_location" : "r.destination";
    String apartment = residence ? "a.code" : "CAST(NULL AS text)";
    String join = residence ? " LEFT JOIN apartment a ON a.id = r.apartment_id" : "";
    var params = new MapSqlParameterSource("limit", limit);
    StringBuilder where = new StringBuilder(" WHERE true");
    if (personId != null) {
      where.append(" AND r.person_id = :person");
      params.addValue("person", personId);
    }
    if (householdId != null) {
      where.append(" AND r.household_id = :household");
      params.addValue("household", householdId);
    }
    if (status != null) {
      where.append(" AND r.status = :status");
      params.addValue("status", status);
    } else {
      // Cancelled records were never in force, so they are exported only when asked for.
      where.append(" AND r.status <> 'CANCELLED'");
    }
    if (dateFrom != null || dateTo != null) {
      where.append(" AND r.effective_period && daterange(CAST(:dateFrom AS date), CAST(:dateTo AS date), '[)')");
      params.addValue("dateFrom", dateFrom).addValue("dateTo", dateTo);
    }
    String sql = "SELECT r.id, " + PERSON_COLUMNS + ", r.household_id, " + apartment + " AS apartment_code, "
        + "r.start_date, r.expected_end_date, r.actual_end_date, r.status, " + place + " AS place, "
        + "r.reason, r.cancelled_at FROM " + table + " r JOIN person p ON p.id = r.person_id" + join
        + where + " ORDER BY r.start_date DESC, r.id LIMIT :limit";
    return jdbc.query(sql, params, (rs, row) -> List.of(
        text(rs.getString("id")), text(rs.getString("full_name")), text(rs.getString("gender")),
        text(rs.getString("national_id")), text(rs.getString("phone")),
        text(rs.getString("household_id")), text(rs.getString("apartment_code")),
        text(rs.getString("start_date")), text(rs.getString("expected_end_date")),
        text(rs.getString("actual_end_date")), text(rs.getString("status")), text(rs.getString("place")),
        text(rs.getString("reason")), text(rs.getString("cancelled_at"))));
  }

  private static String text(String value) {
    return value == null ? "" : value;
  }
}
