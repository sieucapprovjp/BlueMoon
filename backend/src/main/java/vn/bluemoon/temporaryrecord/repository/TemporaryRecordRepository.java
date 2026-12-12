package vn.bluemoon.temporaryrecord.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.common.security.CurrentActor;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordFilter;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordListResponse;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordResponse;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordException;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordType;

/** Owns only the two temporary-record tables. PostgreSQL owns UUIDv7 and effective_period. */
@Repository
public class TemporaryRecordRepository {
  private final NamedParameterJdbcTemplate jdbc;

  public TemporaryRecordRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

  public TemporaryRecordResponse register(TemporaryRecordType type, UUID personId, UUID householdId,
      UUID apartmentId, LocalDate startDate, LocalDate expectedEndDate, String location, String reason) {
    var params = new MapSqlParameterSource()
        .addValue("person", personId).addValue("household", householdId).addValue("apartment", apartmentId)
        .addValue("start", startDate).addValue("end", expectedEndDate)
        .addValue("location", location).addValue("reason", reason).addValue("actor", CurrentActor.accountIdOrNull());
    boolean residence = type == TemporaryRecordType.RESIDENCE;
    String sql = "INSERT INTO " + type.table()
        + " (person_id, household_id, " + (residence ? "apartment_id, " : "")
        + "start_date, expected_end_date, " + type.locationColumn() + ", reason, status, created_by, updated_by)"
        + " VALUES (:person, :household, " + (residence ? ":apartment, " : "")
        + ":start, :end, :location, :reason, 'REGISTERED', :actor, :actor) RETURNING *";
    return write(() -> jdbc.queryForObject(sql, params, (rs, row) -> map(rs, type)));
  }

  public TemporaryRecordResponse lock(TemporaryRecordType type, UUID id) {
    var records = jdbc.query("SELECT * FROM " + type.table() + " WHERE id = :id FOR UPDATE",
        new MapSqlParameterSource("id", id), (rs, row) -> map(rs, type));
    if (records.isEmpty()) throw TemporaryRecordException.notFound();
    return records.get(0);
  }

  /** Writes the merged values; V2's range, temporal FK and exclusion constraint revalidate the new period. */
  public TemporaryRecordResponse update(TemporaryRecordType type, UUID id, LocalDate startDate,
      LocalDate expectedEndDate, String location, String reason) {
    return write(() -> jdbc.queryForObject("UPDATE " + type.table()
        + " SET start_date = :start, expected_end_date = :end, " + type.locationColumn() + " = :location,"
        + " reason = :reason, updated_at = statement_timestamp(), updated_by = :actor"
        + " WHERE id = :id RETURNING *", new MapSqlParameterSource("id", id).addValue("start", startDate)
        .addValue("end", expectedEndDate).addValue("location", location).addValue("reason", reason)
        .addValue("actor", CurrentActor.accountIdOrNull()),
        (rs, row) -> map(rs, type)));
  }

  public TemporaryRecordResponse end(TemporaryRecordType type, UUID id, LocalDate actualEndDate) {
    return write(() -> jdbc.queryForObject("UPDATE " + type.table()
        + " SET status = 'ENDED', actual_end_date = :end, updated_at = statement_timestamp(), updated_by = :actor"
        + " WHERE id = :id RETURNING *", new MapSqlParameterSource("id", id).addValue("end", actualEndDate)
        .addValue("actor", CurrentActor.accountIdOrNull()),
        (rs, row) -> map(rs, type)));
  }

  public TemporaryRecordResponse cancel(TemporaryRecordType type, UUID id) {
    return write(() -> jdbc.queryForObject("UPDATE " + type.table()
        + " SET status = 'CANCELLED', cancelled_at = statement_timestamp(), updated_at = statement_timestamp(),"
        + " updated_by = :actor WHERE id = :id RETURNING *",
        new MapSqlParameterSource("id", id).addValue("actor", CurrentActor.accountIdOrNull()),
        (rs, row) -> map(rs, type)));
  }

  public TemporaryRecordListResponse list(TemporaryRecordType type, TemporaryRecordFilter filter) {
    var params = new MapSqlParameterSource("limit", filter.size()).addValue("offset", filter.offset());
    StringBuilder where = new StringBuilder(" WHERE true");
    if (filter.personId() != null) {
      where.append(" AND person_id = :person"); params.addValue("person", filter.personId());
    }
    if (filter.householdId() != null) {
      where.append(" AND household_id = :household"); params.addValue("household", filter.householdId());
    }
    if (filter.status() != null) {
      where.append(" AND status = :status"); params.addValue("status", filter.status());
    }
    if (filter.dateFrom() != null || filter.dateTo() != null) {
      where.append(" AND effective_period && daterange(CAST(:dateFrom AS date), CAST(:dateTo AS date), '[)')");
      params.addValue("dateFrom", filter.dateFrom()).addValue("dateTo", filter.dateTo());
    }
    long count = jdbc.queryForObject("SELECT count(*) FROM " + type.table() + where, params, Long.class);
    List<TemporaryRecordResponse> items = jdbc.query("SELECT * FROM " + type.table() + where
        + " ORDER BY " + filter.orderBy() + " LIMIT :limit OFFSET :offset", params,
        (rs, row) -> map(rs, type));
    return new TemporaryRecordListResponse(items, filter.page(), filter.size(), count,
        (count + filter.size() - 1) / filter.size());
  }

  private TemporaryRecordResponse map(ResultSet rs, TemporaryRecordType type) throws SQLException {
    boolean residence = type == TemporaryRecordType.RESIDENCE;
    return new TemporaryRecordResponse(rs.getObject("id", UUID.class), rs.getObject("person_id", UUID.class),
        rs.getObject("household_id", UUID.class), residence ? rs.getObject("apartment_id", UUID.class) : null,
        rs.getObject("start_date", LocalDate.class), rs.getObject("expected_end_date", LocalDate.class),
        rs.getObject("actual_end_date", LocalDate.class), residence ? null : rs.getString("destination"),
        residence ? rs.getString("previous_location") : null, rs.getString("reason"), rs.getString("status"),
        instant(rs, "cancelled_at"), instant(rs, "created_at"), instant(rs, "updated_at"));
  }

  private Instant instant(ResultSet rs, String column) throws SQLException {
    OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
    return value == null ? null : value.toInstant();
  }

  private <T> T write(Supplier<T> action) {
    try {
      return action.get();
    } catch (DataIntegrityViolationException ex) {
      // Reference services hold parent key locks; a foreign-key failure here is temporal coverage.
      // Map SQLSTATE only: never return database messages or resident values to the caller.
      for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
        if (cause instanceof SQLException sql) {
          if ("23P01".equals(sql.getSQLState())) {
            throw new TemporaryRecordException(HttpStatus.CONFLICT, "TEMPORARY_RECORD_OVERLAP",
                "A non-cancelled period of this type overlaps for the person.", null);
          }
          if ("23503".equals(sql.getSQLState())) {
            throw TemporaryRecordException.invalid(null,
                "The entire period must be covered by household membership or occupancy.");
          }
          if ("23514".equals(sql.getSQLState())) {
            throw TemporaryRecordException.invalid(null, "The record does not satisfy its constraints.");
          }
        }
      }
      throw ex;
    }
  }
}
