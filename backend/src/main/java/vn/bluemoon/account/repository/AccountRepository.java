package vn.bluemoon.account.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.bluemoon.account.entity.Account;

@Repository
public interface AccountRepository extends JpaRepository<Account, UUID> {

  boolean existsByRole(String role);

  Optional<Account> findByRole(String role);

  Optional<Account> findByEmail(String email);

  boolean existsByEmail(String email);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT a FROM Account a WHERE a.id = :id")
  Optional<Account> lockById(@Param("id") UUID id);
}
