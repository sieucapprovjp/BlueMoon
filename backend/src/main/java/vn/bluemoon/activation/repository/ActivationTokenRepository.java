package vn.bluemoon.activation.repository;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.bluemoon.activation.entity.ActivationToken;

@Repository
public interface ActivationTokenRepository extends JpaRepository<ActivationToken, UUID> {

  Optional<ActivationToken> findByTokenHashAndAccountId(byte[] tokenHash, UUID accountId);

  Optional<ActivationToken> findByTokenHash(byte[] tokenHash);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT t FROM ActivationToken t WHERE t.tokenHash = :tokenHash")
  Optional<ActivationToken> findLockedByTokenHash(@Param("tokenHash") byte[] tokenHash);

  @Query("SELECT t FROM ActivationToken t WHERE t.accountId = :accountId AND t.usedAt IS NULL AND t.invalidatedAt IS NULL")
  Optional<ActivationToken> findUnresolvedByAccountId(@Param("accountId") UUID accountId);
}
