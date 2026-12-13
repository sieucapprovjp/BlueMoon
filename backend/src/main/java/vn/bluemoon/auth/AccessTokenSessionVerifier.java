package vn.bluemoon.auth;

import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.common.security.AuthenticatedAccount;

/** Checks that a signed access token still belongs to an active account session (A4). */
@Service
public class AccessTokenSessionVerifier {
  private final RefreshSessionRepository sessions;

  public AccessTokenSessionVerifier(RefreshSessionRepository sessions) {
    this.sessions = sessions;
  }

  @Transactional(readOnly = true)
  public boolean isActive(AuthenticatedAccount principal) {
    Instant now = Instant.now();
    return sessions.existsActiveByAccountAndFamily(
        principal.accountId(), principal.sessionId(), Account.STATUS_ACTIVE, now);
  }
}
