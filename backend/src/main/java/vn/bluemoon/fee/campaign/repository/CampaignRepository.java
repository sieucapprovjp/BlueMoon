package vn.bluemoon.fee.campaign.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.bluemoon.common.security.CurrentActor;
import vn.bluemoon.fee.campaign.CampaignStatus;
import vn.bluemoon.fee.campaign.dto.CampaignResponse;

@Repository
public class CampaignRepository {
  private static final String COLUMNS = """
      id, name, description, start_date, end_date, target_amount, suggested_amount,
      status, created_at, updated_at
      """;

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "name", "name",
      "startDate", "start_date",
      "endDate", "end_date",
      "status", "status",
      "createdAt", "created_at");

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public CampaignRepository(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
    this.named = named;
    this.jdbc = jdbc;
  }

  public List<CampaignResponse> findAll(String q, CampaignStatus status, LocalDate dateFrom,
      LocalDate dateTo, Sort sort, int limit, long offset) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("limit", limit)
        .addValue("offset", offset);
    String where = where(q, status, dateFrom, dateTo, params);
    return named.query("SELECT " + COLUMNS + " FROM contribution_campaign" + where
        + " ORDER BY " + orderBy(sort) + " LIMIT :limit OFFSET :offset", params, this::map);
  }

  public long count(String q, CampaignStatus status, LocalDate dateFrom, LocalDate dateTo) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(q, status, dateFrom, dateTo, params);
    Long count = named.queryForObject(
        "SELECT count(*) FROM contribution_campaign" + where, params, Long.class);
    return count == null ? 0 : count;
  }

  public Optional<CampaignResponse> findById(UUID id) {
    return jdbc.query("SELECT " + COLUMNS + " FROM contribution_campaign WHERE id = ?",
        this::map, id).stream().findFirst();
  }

  public Optional<CampaignStatus> lockStatus(UUID id) {
    return jdbc.query("SELECT status FROM contribution_campaign WHERE id = ? FOR UPDATE",
        (rs, row) -> CampaignStatus.valueOf(rs.getString("status")), id).stream().findFirst();
  }

  public UUID insert(String name, String description, LocalDate startDate, LocalDate endDate,
      Long targetAmount, Long suggestedAmount) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("name", name, Types.VARCHAR)
        .addValue("description", description, Types.VARCHAR)
        .addValue("start", startDate, Types.DATE)
        .addValue("end", endDate, Types.DATE)
        .addValue("target", targetAmount, Types.BIGINT)
        .addValue("suggested", suggestedAmount, Types.BIGINT)
        .addValue("actor", CurrentActor.accountIdOrNull());
    return named.queryForObject("""
        INSERT INTO contribution_campaign
          (name, description, start_date, end_date, target_amount, suggested_amount, status,
           created_by, updated_by)
        VALUES (:name, :description, CAST(:start AS date), CAST(:end AS date),
                :target, :suggested, 'DRAFT', :actor, :actor)
        RETURNING id
        """, params, UUID.class);
  }

  public void update(UUID id, String name, String description, LocalDate startDate,
      LocalDate endDate, Long targetAmount, Long suggestedAmount) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("id", id)
        .addValue("name", name, Types.VARCHAR)
        .addValue("description", description, Types.VARCHAR)
        .addValue("start", startDate, Types.DATE)
        .addValue("end", endDate, Types.DATE)
        .addValue("target", targetAmount, Types.BIGINT)
        .addValue("suggested", suggestedAmount, Types.BIGINT)
        .addValue("actor", CurrentActor.accountIdOrNull());
    named.update("""
        UPDATE contribution_campaign
        SET name = :name,
            description = :description,
            start_date = CAST(:start AS date),
            end_date = CAST(:end AS date),
            target_amount = :target,
            suggested_amount = :suggested,
            updated_at = CURRENT_TIMESTAMP,
            updated_by = :actor
        WHERE id = :id
        """, params);
  }

  public void updateStatus(UUID id, CampaignStatus status) {
    jdbc.update("""
        UPDATE contribution_campaign
        SET status = ?, updated_at = CURRENT_TIMESTAMP, updated_by = ?
        WHERE id = ?
        """, status.name(), CurrentActor.accountIdOrNull(), id);
  }

  public boolean hasNonReversedReceipt(UUID campaignId) {
    Boolean result = jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM contribution_receipt r
          WHERE r.contribution_campaign_id = ?
            AND NOT EXISTS (
              SELECT 1 FROM contribution_receipt_reversal reversal
              WHERE reversal.contribution_receipt_id = r.id
            )
        )
        """, Boolean.class, campaignId);
    return Boolean.TRUE.equals(result);
  }

  private String where(String q, CampaignStatus status, LocalDate dateFrom, LocalDate dateTo,
      MapSqlParameterSource params) {
    StringBuilder where = new StringBuilder(" WHERE TRUE");
    if (q != null && !q.isBlank()) {
      where.append(" AND lower(name) LIKE :q ESCAPE '\\'");
      params.addValue("q", "%" + escapeLike(q.trim().toLowerCase(Locale.ROOT)) + "%");
    }
    if (status != null) {
      where.append(" AND status = :status");
      params.addValue("status", status.name());
    }
    if (dateFrom != null) {
      where.append(" AND end_date >= :dateFrom");
      params.addValue("dateFrom", dateFrom, Types.DATE);
    }
    if (dateTo != null) {
      where.append(" AND start_date < :dateTo");
      params.addValue("dateTo", dateTo, Types.DATE);
    }
    return where.toString();
  }

  private String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  private String orderBy(Sort sort) {
    if (sort == null || sort.isUnsorted()) return "start_date DESC, id ASC";
    StringBuilder order = new StringBuilder();
    for (Sort.Order entry : sort) {
      String column = SORT_COLUMNS.get(entry.getProperty());
      if (column == null) throw new IllegalArgumentException("Unsupported sort field");
      if (!order.isEmpty()) order.append(", ");
      order.append(column).append(entry.isAscending() ? " ASC" : " DESC");
    }
    return order.append(", id ASC").toString();
  }

  private CampaignResponse map(ResultSet rs, int row) throws SQLException {
    return new CampaignResponse(
        rs.getObject("id", UUID.class),
        rs.getString("name"),
        rs.getString("description"),
        rs.getObject("start_date", LocalDate.class),
        rs.getObject("end_date", LocalDate.class),
        rs.getObject("target_amount", Long.class),
        rs.getObject("suggested_amount", Long.class),
        CampaignStatus.valueOf(rs.getString("status")),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
