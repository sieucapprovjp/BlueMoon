package vn.bluemoon.account.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.bluemoon.account.entity.Account;

@Repository
public interface AccountRepository extends JpaRepository<Account, UUID> {

  boolean existsByRole(String role);

  Optional<Account> findByRole(String role);
}
