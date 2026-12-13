package vn.bluemoon.fee.collection.reference;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lane E's read-only bridge to the household and campaign tables, following the E2 apartment bridge:
 * plain SQL over the approved schema, plain records out, no other feature's entity or repository.
 * Replace it with the lane B/C reference services when they publish one.
 */
@Repository
public class CollectionReferenceRepository {
  private final JdbcTemplate jdbc;

  public CollectionReferenceRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Locks the campaign row shared, so a concurrent cancel (which locks it exclusively) waits for us. */
  public Optional<ContributionReference.Campaign> lockCampaignShared(UUID id) {
    return jdbc.query("""
        SELECT id, name, status, start_date, end_date
        FROM contribution_campaign WHERE id = ? FOR SHARE
        """, (rs, row) -> new ContributionReference.Campaign(rs.getObject("id", UUID.class),
            rs.getString("name"), rs.getString("status"),
            rs.getObject("start_date", LocalDate.class), rs.getObject("end_date", LocalDate.class)),
        id).stream().findFirst();
  }

  public boolean householdExists(UUID id) {
    Boolean exists = jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM household WHERE id = ?)", Boolean.class, id);
    return Boolean.TRUE.equals(exists);
  }

  public boolean personExists(UUID id) {
    Boolean exists = jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM person WHERE id = ?)", Boolean.class, id);
    return Boolean.TRUE.equals(exists);
  }

  /** The occupancy of the household that covers the given business date, if any. */
  public Optional<ContributionReference.Occupancy> occupancyOn(UUID householdId, LocalDate date) {
    return jdbc.query("""
        SELECT o.id, o.apartment_id, a.code
        FROM household_occupancy o
        JOIN apartment a ON a.id = o.apartment_id
        WHERE o.household_id = ? AND o.valid_period @> CAST(? AS date)
        """, (rs, row) -> new ContributionReference.Occupancy(rs.getObject("id", UUID.class),
            rs.getObject("apartment_id", UUID.class), rs.getString("code")),
        householdId, date).stream().findFirst();
  }
}
