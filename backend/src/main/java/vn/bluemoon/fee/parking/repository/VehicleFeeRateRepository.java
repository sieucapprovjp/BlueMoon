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
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.dto.VehicleFeeRateResponse;

@Repository
public class VehicleFeeRateRepository {
  private static final String COLUMNS = """
      id, fee_code, rate_vnd_per_vehicle,
      lower(valid_months) AS effective_from,
      CASE WHEN upper_inf(valid_months) THEN NULL ELSE upper(valid_months) END AS effective_to,
      created_at, updated_at
      """;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "feeCode", "fee_code",
      "effectiveFrom", "effective_from",
      "rateVndPerVehicle", "rate_vnd_per_vehicle",
      "createdAt", "created_at");

  /** The rate selected for a billing month. */
  public record RateSnapshot(ParkingFeeCode feeCode, UUID rateId, long rateVndPerVehicle) {}

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public VehicleFeeRateRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<VehicleFeeRateResponse> findAll(ParkingFeeCode code, LocalDate effectiveMonth,
      Sort sort, int limit, long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit).addValue("offset", offset);
    String where = where(code, effectiveMonth, params);
    return named.query("SELECT " + COLUMNS + " FROM vehicle_fee_rate" + where + " ORDER BY "
        + orderBy(sort) + " LIMIT :limit OFFSET :offset", params, this::map);
  }

  public long count(ParkingFeeCode code, LocalDate effectiveMonth) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(code, effectiveMonth, params);
    Long count = named.queryForObject("SELECT count(*) FROM vehicle_fee_rate" + where, params,
        Long.class);
    return count == null ? 0 : count;
  }

  public Optional<VehicleFeeRateResponse> findById(UUID id) {
    return jdbc.query("SELECT " + COLUMNS + " FROM vehicle_fee_rate WHERE id = ?", this::map, id)
        .stream().findFirst();
  }

  public Optional<VehicleFeeRateResponse> findLockedById(UUID id) {
    return jdbc.query("SELECT " + COLUMNS + " FROM vehicle_fee_rate WHERE id = ? FOR UPDATE",
        this::map, id).stream().findFirst();
  }

  public UUID insert(ParkingFeeCode code, long rate, LocalDate from, LocalDate to, UUID actor) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("code", code.name()).addValue("rate", rate)
        .addValue("from", from, Types.DATE).addValue("to", to, Types.DATE)
        .addValue("actor", actor);
    return named.queryForObject("""
        INSERT INTO vehicle_fee_rate (fee_code, rate_vnd_per_vehicle, valid_months, created_by, updated_by)
        VALUES (:code, :rate, daterange(CAST(:from AS date), CAST(:to AS date), '[)'), :actor, :actor)
        RETURNING id
        """, params, UUID.class);
  }

  public void close(UUID id, LocalDate effectiveTo, UUID actor) {
    jdbc.update("""
        UPDATE vehicle_fee_rate
        SET valid_months = daterange(lower(valid_months), ?, '[)'),
            updated_at = CURRENT_TIMESTAMP, updated_by = ?
        WHERE id = ?
        """, effectiveTo, actor, id);
  }

  public Optional<RateSnapshot> effectiveRate(ParkingFeeCode code, LocalDate month) {
    return jdbc.query("""
        SELECT id, fee_code, rate_vnd_per_vehicle FROM vehicle_fee_rate
        WHERE fee_code = ? AND valid_months @> CAST(? AS date)
        ORDER BY lower(valid_months) DESC LIMIT 1
        """, (rs, row) -> new RateSnapshot(ParkingFeeCode.valueOf(rs.getString("fee_code")),
            rs.getObject("id", UUID.class), rs.getLong("rate_vnd_per_vehicle")), code.name(), month)
        .stream().findFirst();
  }

  private String where(ParkingFeeCode code, LocalDate effectiveMonth, MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (code != null) {
      where.append(" AND fee_code = :code");
      params.addValue("code", code.name());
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

  private VehicleFeeRateResponse map(ResultSet rs, int row) throws SQLException {
    return new VehicleFeeRateResponse(
        rs.getObject("id", UUID.class),
        ParkingFeeCode.valueOf(rs.getString("fee_code")),
        rs.getLong("rate_vnd_per_vehicle"),
        rs.getObject("effective_from", LocalDate.class),
        rs.getObject("effective_to", LocalDate.class),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
