package vn.bluemoon.residentaccount;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ResidentRefreshSessionRepository {
  public record Session(UUID id, UUID residentAccountId, UUID tokenFamilyId, Instant expiresAt,
      Instant revokedAt) {}

  private final JdbcTemplate jdbc;

  public ResidentRefreshSessionRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public UUID insert(UUID accountId, UUID familyId, byte[] tokenHash, UUID rotatedFromId, Instant issuedAt,
      Instant expiresAt) {
    return jdbc.queryForObject("""
        INSERT INTO resident_refresh_session
            (resident_account_id, token_family_id, token_hash, rotated_from_id, issued_at, expires_at)
        VALUES (?, ?, ?, ?, ?, ?)
        RETURNING id
        """, UUID.class, accountId, familyId, tokenHash, rotatedFromId, Timestamp.from(issuedAt),
        Timestamp.from(expiresAt));
  }

  public Optional<Session> lockByTokenHash(byte[] tokenHash) {
    return jdbc.query("""
        SELECT id, resident_account_id, token_family_id, expires_at, revoked_at
        FROM resident_refresh_session WHERE token_hash = ? FOR UPDATE
        """, (rs, row) -> map(rs), tokenHash).stream().findFirst();
  }

  public void markRotated(UUID sessionId, Instant now) {
    jdbc.update("""
        UPDATE resident_refresh_session
        SET last_used_at = ?, revoked_at = ?, revocation_reason = 'ROTATED'
        WHERE id = ? AND revoked_at IS NULL
        """, Timestamp.from(now), Timestamp.from(now), sessionId);
  }

  public boolean hasActiveFamily(UUID accountId, UUID familyId) {
    Boolean found = jdbc.queryForObject("""
        SELECT EXISTS (SELECT 1 FROM resident_refresh_session
                       WHERE resident_account_id = ? AND token_family_id = ? AND revoked_at IS NULL)
        """, Boolean.class, accountId, familyId);
    return Boolean.TRUE.equals(found);
  }

  public void revokeFamily(UUID familyId, Instant now, String reason) {
    jdbc.update("""
        UPDATE resident_refresh_session SET revoked_at = ?, revocation_reason = ?
        WHERE token_family_id = ? AND revoked_at IS NULL
        """, Timestamp.from(now), reason, familyId);
  }

  public void revokeAccount(UUID accountId, Instant now, String reason) {
    jdbc.update("""
        UPDATE resident_refresh_session SET revoked_at = ?, revocation_reason = ?
        WHERE resident_account_id = ? AND revoked_at IS NULL
        """, Timestamp.from(now), reason, accountId);
  }

  private static Session map(ResultSet rs) throws SQLException {
    return new Session(rs.getObject("id", UUID.class), rs.getObject("resident_account_id", UUID.class),
        rs.getObject("token_family_id", UUID.class), rs.getTimestamp("expires_at").toInstant(),
        rs.getTimestamp("revoked_at") == null ? null : rs.getTimestamp("revoked_at").toInstant());
  }
}
