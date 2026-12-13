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

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<RefreshSession> findByTokenHash(byte[] tokenHash);

  @Query("SELECT s FROM RefreshSession s WHERE s.tokenFamilyId = :familyId AND s.revokedAt IS NULL")
  List<RefreshSession> findActiveByFamily(@Param("familyId") UUID familyId);

  @Modifying
  @Query("UPDATE RefreshSession s SET s.revokedAt = :at, s.revocationReason = :reason "
      + "WHERE s.tokenFamilyId = :familyId AND s.revokedAt IS NULL")
  int revokeFamily(@Param("familyId") UUID familyId, @Param("at") Instant at, @Param("reason") String reason);
}
