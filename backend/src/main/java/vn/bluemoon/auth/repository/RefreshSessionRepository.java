package vn.bluemoon.auth.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.bluemoon.auth.entity.RefreshSession;

@Repository
public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {

  Optional<RefreshSession> findByTokenHash(byte[] tokenHash);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT s FROM RefreshSession s WHERE s.tokenHash = :tokenHash")
  Optional<RefreshSession> findLockedByTokenHash(@Param("tokenHash") byte[] tokenHash);

  List<RefreshSession> findByTokenFamilyId(UUID tokenFamilyId);

  List<RefreshSession> findByAccountIdAndRevokedAtIsNull(UUID accountId);

  @Query("SELECT s FROM RefreshSession s WHERE s.accountId = :accountId AND s.revokedAt IS NULL")
  List<RefreshSession> findActiveByAccountId(@Param("accountId") UUID accountId);
}
