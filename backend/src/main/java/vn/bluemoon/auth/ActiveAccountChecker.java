package vn.bluemoon.auth;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Access tokens are stateless, so a disabled account would otherwise stay authorized until its token expires.
 * The filter asks this check on every authenticated request (one primary-key lookup).
 */
@Component
public class ActiveAccountChecker {
  private final JdbcTemplate jdbc;

  public ActiveAccountChecker(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public boolean isActive(UUID accountId) {
    Boolean active = jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM account WHERE id = ? AND status = 'ACTIVE')", Boolean.class, accountId);
    return Boolean.TRUE.equals(active);
  }
}
