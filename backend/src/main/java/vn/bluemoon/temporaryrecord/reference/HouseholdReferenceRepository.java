package vn.bluemoon.temporaryrecord.reference;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class HouseholdReferenceRepository {
  private final JdbcTemplate jdbc;

  public HouseholdReferenceRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

  public boolean lockHousehold(UUID id) {
    return !jdbc.queryForList("SELECT id FROM household WHERE id = ? FOR KEY SHARE", UUID.class, id).isEmpty();
  }

  public java.util.Optional<Boolean> lockHouseholdForOccupancy(UUID id) {
    return jdbc.queryForList("SELECT closed_at IS NULL FROM household WHERE id = ? FOR UPDATE",
        Boolean.class, id).stream().findFirst();
  }

  public boolean lockCurrentMembership(UUID householdId, UUID personId, LocalDate date) {
    return !jdbc.queryForList("""
        SELECT id FROM household_membership
        WHERE household_id = ? AND person_id = ? AND valid_period @> CAST(? AS date)
        FOR SHARE
        """, UUID.class, householdId, personId, date).isEmpty();
  }

    public boolean hasTemporaryRecordCovering(UUID householdId, UUID personId, LocalDate endDate) {
    return Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM temporary_absence
           WHERE household_id = ? AND person_id = ?
             AND (upper_inf(effective_period) OR upper(effective_period) > ?)
        ) OR EXISTS (
          SELECT 1 FROM temporary_residence
           WHERE household_id = ? AND person_id = ?
             AND (upper_inf(effective_period) OR upper(effective_period) > ?)
        )
        """, Boolean.class,
        householdId, personId, endDate,
        householdId, personId, endDate));
  }
}
