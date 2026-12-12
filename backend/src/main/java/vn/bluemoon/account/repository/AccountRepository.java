package vn.bluemoon.account.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import vn.bluemoon.account.entity.Account;

@Repository
public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByEmailIgnoreCase(String email);

    @Query("SELECT COUNT(a) FROM Account a WHERE a.role = 'ACCOUNT_ADMIN'")
    long countByRole(String role);

    Optional<Account> findByRole(String role);

    @Query("SELECT a FROM Account a WHERE a.id = :id FOR UPDATE")
    Optional<Account> findLockedById(UUID id);
}
