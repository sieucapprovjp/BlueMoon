package vn.bluemoon.residentaccount;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ResidentAccountChecker {
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private final JdbcTemplate jdbc;

  public ResidentAccountChecker(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public boolean isActive(UUID accountId, UUID sessionFamilyId) {
    Boolean active = jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1
          FROM resident_account ra
          JOIN household h ON h.id = ra.household_id AND h.closed_at IS NULL
          JOIN household_head_term ht ON ht.id = ra.head_term_id
              AND ht.household_id = ra.household_id
              AND ht.person_id = ra.representative_person_id
              AND ht.valid_period @> CAST(? AS date)
          JOIN person p ON p.id = ra.representative_person_id AND p.email = ra.email
          JOIN resident_refresh_session s ON s.resident_account_id = ra.id
              AND s.token_family_id = ? AND s.revoked_at IS NULL AND s.expires_at > statement_timestamp()
          WHERE ra.id = ? AND ra.status = 'ACTIVE'
        )
        """, Boolean.class, LocalDate.now(BUILDING_ZONE), sessionFamilyId, accountId);
    return Boolean.TRUE.equals(active);
  }
}
