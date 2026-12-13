package vn.bluemoon.fee.rate.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.common.security.CurrentActor;
import vn.bluemoon.fee.rate.FeeCode;
import vn.bluemoon.fee.rate.dto.FeeRateResponse;

@Repository
public class FeeRateRepository {
  private static final String COLUMNS = """
      id, fee_code, rate_vnd_per_square_meter,
      lower(valid_months) AS effective_from,
      CASE WHEN upper_inf(valid_months) THEN NULL ELSE upper(valid_months) END AS effective_to,
      created_at, updated_at
      """;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "feeCode", "fee_code",
      "effectiveFrom", "effective_from",
      "rateVndPerSquareMeter", "rate_vnd_per_square_meter",
      "createdAt", "created_at");

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public FeeRateRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<FeeRateResponse> findAll(FeeCode feeCode, LocalDate effectiveMonth, Sort sort,
      int limit, long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit)
        .addValue("offset", offset);
    String where = where(feeCode, effectiveMonth, params);
    return named.query("SELECT " + COLUMNS + " FROM fee_rate" + where
        + " ORDER BY " + orderBy(sort) + " LIMIT :limit OFFSET :offset", params, this::map);
  }

  public long count(FeeCode feeCode, LocalDate effectiveMonth) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(feeCode, effectiveMonth, params);
    Long count = named.queryForObject("SELECT count(*) FROM fee_rate" + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<FeeRateResponse> findById(UUID id) {
    return jdbc.query("SELECT " + COLUMNS + " FROM fee_rate WHERE id = ?", this::map, id)
        .stream().findFirst();
  }

  public Optional<FeeRateResponse> findLockedById(UUID id) {
    return jdbc.query("SELECT " + COLUMNS + " FROM fee_rate WHERE id = ? FOR UPDATE", this::map, id)
        .stream().findFirst();
  }

  public UUID insert(FeeCode feeCode, long rate, LocalDate effectiveFrom, LocalDate effectiveTo) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("code", feeCode.name())
        .addValue("rate", rate)
        .addValue("from", effectiveFrom, Types.DATE)
        .addValue("to", effectiveTo, Types.DATE)
        .addValue("actor", CurrentActor.accountIdOrNull());
    return named.queryForObject("""
        INSERT INTO fee_rate (fee_code, rate_vnd_per_square_meter, valid_months,
                              created_by, updated_by)
        VALUES (:code, :rate, daterange(CAST(:from AS date), CAST(:to AS date), '[)'),
                :actor, :actor)
        RETURNING id
        """, params, UUID.class);
  }

  public void close(UUID id, LocalDate effectiveTo) {
    jdbc.update("""
        UPDATE fee_rate
        SET valid_months = daterange(lower(valid_months), ?, '[)'),
            updated_at = CURRENT_TIMESTAMP,
            updated_by = ?
        WHERE id = ?
        """, effectiveTo, CurrentActor.accountIdOrNull(), id);
  }

  private String where(FeeCode feeCode, LocalDate effectiveMonth, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (feeCode != null) {
      where.append(" AND fee_code = :code");
      params.addValue("code", feeCode.name());
    }
    if (effectiveMonth != null) {
      where.append(" AND valid_months @> CAST(:month AS date)");
      params.addValue("month", effectiveMonth, Types.DATE);
    }
    return where.toString();
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "effective_from ASC, id ASC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", id ASC").toString();
  }

  private FeeRateResponse map(ResultSet rs, int row) throws SQLException {
    return new FeeRateResponse(
        rs.getObject("id", UUID.class),
        FeeCode.valueOf(rs.getString("fee_code")),
        rs.getLong("rate_vnd_per_square_meter"),
        rs.getObject("effective_from", LocalDate.class),
        rs.getObject("effective_to", LocalDate.class),
        rs.getObject("created_at", java.time.OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", java.time.OffsetDateTime.class).toInstant());
  }
}
