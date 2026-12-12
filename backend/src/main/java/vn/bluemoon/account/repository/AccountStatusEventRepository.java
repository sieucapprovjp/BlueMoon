package vn.bluemoon.account.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.bluemoon.account.entity.AccountStatusEvent;

@Repository
public interface AccountStatusEventRepository extends JpaRepository<AccountStatusEvent, UUID> {

  List<AccountStatusEvent> findByAccountIdOrderByChangedAtDesc(UUID accountId);
}
