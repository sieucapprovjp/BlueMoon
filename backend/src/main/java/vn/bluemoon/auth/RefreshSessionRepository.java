package vn.bluemoon.auth;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.bluemoon.account.entity.Account;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<RefreshSession> findByTokenHash(byte[] tokenHash);

  @Query("SELECT s FROM RefreshSession s WHERE s.tokenFamilyId = :familyId AND s.revokedAt IS NULL")
  List<RefreshSession> findActiveByFamily(@Param("familyId") UUID familyId);

  @Query("""
      SELECT CASE WHEN COUNT(s) > 0 THEN TRUE ELSE FALSE END
      FROM RefreshSession s, Account a
      WHERE a.id = :accountId AND a.status = :activeStatus
        AND s.accountId = a.id AND s.tokenFamilyId = :familyId
        AND s.revokedAt IS NULL AND s.expiresAt > :now
      """)
  boolean existsActiveByAccountAndFamily(@Param("accountId") UUID accountId,
      @Param("familyId") UUID tokenFamilyId, @Param("activeStatus") String activeStatus,
      @Param("now") Instant now);

  @Modifying
  @Query("UPDATE RefreshSession s SET s.revokedAt = :at, s.revocationReason = :reason "
      + "WHERE s.tokenFamilyId = :familyId AND s.revokedAt IS NULL")
  int revokeFamily(@Param("familyId") UUID familyId, @Param("at") Instant at, @Param("reason") String reason);

  /** Disable and password reset end every session of the account. */
  @Modifying
  @Query("UPDATE RefreshSession s SET s.revokedAt = :at, s.revocationReason = :reason "
      + "WHERE s.accountId = :accountId AND s.revokedAt IS NULL")
  int revokeAllForAccount(@Param("accountId") UUID accountId, @Param("at") Instant at,
      @Param("reason") String reason);

  /** Password change keeps only the caller's current token family (FR-AUTH-013). */
  @Modifying
  @Query("UPDATE RefreshSession s SET s.revokedAt = :at, s.revocationReason = :reason "
      + "WHERE s.accountId = :accountId AND s.tokenFamilyId <> :keepFamilyId AND s.revokedAt IS NULL")
  int revokeOtherFamilies(@Param("accountId") UUID accountId, @Param("keepFamilyId") UUID keepFamilyId,
      @Param("at") Instant at, @Param("reason") String reason);
}
