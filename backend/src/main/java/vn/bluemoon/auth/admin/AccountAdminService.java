package vn.bluemoon.auth.admin;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.auth.AuthException;
import vn.bluemoon.auth.RefreshSessionRepository;

/**
 * Administrator-only account operations (FR-AUTH-004, 009, 010, 012). Role enforcement happens in
 * {@code SecurityConfig}; the actor id comes from the caller. Emails are sent by the controller after
 * these transactions commit (ADR-012).
 */
@Service
public class AccountAdminService {

  /** An account that now has a pending activation link to email. */
  public record Issued(Account account, String rawToken) {}

  private final AccountRepository accounts;
  private final AccountStatusEventRepository events;
  private final ActivationTokenService tokens;
  private final RefreshSessionRepository sessions;

  public AccountAdminService(AccountRepository accounts, AccountStatusEventRepository events,
      ActivationTokenService tokens, RefreshSessionRepository sessions) {
    this.accounts = accounts;
    this.events = events;
    this.tokens = tokens;
    this.sessions = sessions;
  }

  @Transactional(readOnly = true)
  public Page<Account> list(int page, int size) {
    if (page < 0 || size < 1 || size > 100) {
      throw new AuthException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED",
          "page must be at least 0 and size must be between 1 and 100.");
    }
    return accounts.findAll(PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
  }

  @Transactional
  public Issued issueStaff(String email, String fullName, String phone, UUID actorId) {
    String normalized = Account.normalizeEmail(email);
    if (accounts.existsByEmail(normalized)) {
      throw emailTaken();
    }
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    Account account = new Account();
    account.setEmail(normalized);
    account.setFullName(fullName);
    account.setPhone(phone == null || phone.isBlank() ? null : phone.trim());
    account.setRole(Account.ROLE_STAFF);
    account.setStatus(Account.STATUS_PENDING_ACTIVATION);
    account.setCreatedAt(now);
    account.setUpdatedAt(now);
    account.setCreatedBy(actorId);
    account.setUpdatedBy(actorId);
    Account saved;
    try {
      saved = accounts.saveAndFlush(account);
    } catch (org.springframework.dao.DataIntegrityViolationException ex) {
      throw emailTaken(); // lost a race with a concurrent issue of the same email
    }
    recordEvent(saved.getId(), null, Account.STATUS_PENDING_ACTIVATION, "Issued by administrator", actorId, now);
    return new Issued(saved, tokens.createToken(saved.getId(), actorId));
  }

  /** Invalidates every earlier link and issues a new 24-hour link (FR-AUTH-009). */
  @Transactional
  public Issued issueReplacementLink(UUID id, UUID actorId) {
    Account account = lock(id);
    if (!Account.STATUS_PENDING_ACTIVATION.equals(account.getStatus())) {
      throw conflict("The account is not pending activation, so a replacement link cannot be issued.");
    }
    return new Issued(account, tokens.createReplacementToken(id, actorId));
  }

  @Transactional
  public Account disable(UUID id, String reason, UUID actorId) {
    Account account = lock(id);
    if (Account.ROLE_ADMIN.equals(account.getRole())) {
      throw conflict("The account administrator cannot be disabled.");
    }
    if (!Account.STATUS_ACTIVE.equals(account.getStatus())) {
      throw conflict("The account is not active.");
    }
    Instant now = change(account, Account.STATUS_DISABLED, reason, actorId);
    sessions.revokeAllForAccount(id, now, "ACCOUNT_DISABLED");
    return account;
  }

  @Transactional
  public Account restore(UUID id, String reason, UUID actorId) {
    Account account = lock(id);
    if (!Account.STATUS_DISABLED.equals(account.getStatus())) {
      throw conflict("The account is not disabled.");
    }
    change(account, Account.STATUS_ACTIVE, reason, actorId);
    return account;
  }

  private Instant change(Account account, String to, String reason, UUID actorId) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    String from = account.getStatus();
    account.setStatus(to);
    account.setUpdatedAt(now);
    account.setUpdatedBy(actorId);
    accounts.saveAndFlush(account);
    recordEvent(account.getId(), from, to, reason.trim(), actorId, now);
    return now;
  }

  private void recordEvent(UUID accountId, String from, String to, String reason, UUID actorId, Instant at) {
    AccountStatusEvent event = new AccountStatusEvent();
    event.setAccountId(accountId);
    event.setFromStatus(from);
    event.setToStatus(to);
    event.setReason(reason);
    event.setChangedAt(at);
    event.setChangedByAccountId(actorId);
    events.save(event);
  }

  private Account lock(UUID id) {
    return accounts.lockById(id).orElseThrow(() ->
        new AuthException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "The account does not exist."));
  }

  private static AuthException conflict(String message) {
    return new AuthException(HttpStatus.CONFLICT, "DATA_CONFLICT", message);
  }

  private static AuthException emailTaken() {
    return conflict("An account already exists for this email.");
  }
}
