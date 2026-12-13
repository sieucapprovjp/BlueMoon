package vn.bluemoon.auth.reset;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT t FROM PasswordResetToken t WHERE t.tokenHash = :tokenHash")
  Optional<PasswordResetToken> lockByTokenHash(@Param("tokenHash") byte[] tokenHash);

  @Query("SELECT t FROM PasswordResetToken t WHERE t.accountId = :accountId AND t.usedAt IS NULL AND t.invalidatedAt IS NULL")
  Optional<PasswordResetToken> findUnresolvedByAccountId(@Param("accountId") UUID accountId);
}
