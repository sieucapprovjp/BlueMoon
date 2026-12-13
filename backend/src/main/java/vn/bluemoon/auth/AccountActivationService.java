package vn.bluemoon.auth;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.entity.ActivationToken;
import vn.bluemoon.activation.repository.ActivationTokenRepository;
import vn.bluemoon.activation.service.ActivationTokenService;

/** activateAccount: consumes a single-use 24-hour link and lets the staff member choose a password (ADR-005). */
@Service
public class AccountActivationService {
  private final AccountRepository accounts;
  private final ActivationTokenRepository tokens;
  private final AccountStatusEventRepository events;
  private final PasswordEncoder encoder;

  public AccountActivationService(AccountRepository accounts, ActivationTokenRepository tokens,
      AccountStatusEventRepository events, PasswordEncoder encoder) {
    this.accounts = accounts;
    this.tokens = tokens;
    this.events = events;
    this.encoder = encoder;
  }

  @Transactional
  public Account activate(UUID accountId, String rawToken, String newPassword) {
    Account account = accounts.lockById(accountId)
        .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND",
            "The account does not exist."));
    if (!Account.STATUS_PENDING_ACTIVATION.equals(account.getStatus())) {
      throw new AuthException(HttpStatus.CONFLICT, "DATA_CONFLICT", "The account is already activated or disabled.");
    }
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    ActivationToken token = tokens.lockByTokenHashAndAccountId(ActivationTokenService.hashToken(rawToken), accountId)
        .filter(t -> t.getUsedAt() == null && t.getInvalidatedAt() == null && t.getExpiresAt().isAfter(now))
        .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
            "The activation link is invalid or expired."));
    if (!PasswordPolicy.isValid(newPassword)) {
      throw new AuthException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED",
          "The password must have at least 8 characters with an uppercase letter, a lowercase letter, and a digit.");
    }
    token.setUsedAt(now);
    account.setPasswordHash(encoder.encode(newPassword));
    account.setStatus(Account.STATUS_ACTIVE);
    account.setActivatedAt(now);
    accounts.saveAndFlush(account);
    AccountStatusEvent event = new AccountStatusEvent();
    event.setAccountId(accountId);
    event.setFromStatus(Account.STATUS_PENDING_ACTIVATION);
    event.setToStatus(Account.STATUS_ACTIVE);
    event.setChangedAt(now);
    events.save(event);
    return account;
  }
}
