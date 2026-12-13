package vn.bluemoon.account.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.exception.AccountNotFoundException;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.auth.exception.AccountConflictException;
import vn.bluemoon.auth.service.RefreshSessionService;
import vn.bluemoon.event.AccountCreatedEvent;

/**
 * Administrator-issued staff account lifecycle (ADR-004/005/009, FR-AUTH-004..012).
 * Emails are dispatched through the post-commit {@link AccountCreatedEvent}; a send
 * failure never rolls back account/token creation (ADR-012 point 4).
 */
@Service
@Transactional
public class AccountService {

  private static final Logger log = LoggerFactory.getLogger(AccountService.class);

  private final AccountRepository accountRepository;
  private final AccountStatusEventRepository accountStatusEventRepository;
  private final ActivationTokenService activationTokenService;
  private final RefreshSessionService refreshSessionService;
  private final ApplicationEventPublisher eventPublisher;

  public AccountService(
      AccountRepository accountRepository,
      AccountStatusEventRepository accountStatusEventRepository,
      ActivationTokenService activationTokenService,
      RefreshSessionService refreshSessionService,
      ApplicationEventPublisher eventPublisher) {
    this.accountRepository = accountRepository;
    this.accountStatusEventRepository = accountStatusEventRepository;
    this.activationTokenService = activationTokenService;
    this.refreshSessionService = refreshSessionService;
    this.eventPublisher = eventPublisher;
  }

  public static final class IssueResult {
    private final Account account;
    private final AccountCreatedEvent delivery;

    private IssueResult(Account account, AccountCreatedEvent delivery) {
      this.account = account;
      this.delivery = delivery;
    }

    public Account account() { return account; }
    public boolean activationEmailSent() { return delivery.sent(); }
  }

  public IssueResult issueStaffAccount(String email, String fullName, String phone, UUID actorId) {
    String normalizedEmail = Account.normalizeEmail(email);
    if (normalizedEmail == null) {
      throw new AccountConflictException("A valid email is required to issue an account.");
    }
    if (accountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
      throw new AccountConflictException("An account already exists for the normalized email.");
    }
    String resolvedFullName = fullName == null ? "" : fullName.trim();
    if (resolvedFullName.isEmpty()) {
      throw new AccountConflictException("Full name is required to issue an account.");
    }

    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    Account account = new Account();
    account.setEmail(normalizedEmail);
    account.setFullName(resolvedFullName);
    account.setPhone(phone == null || phone.isBlank() ? null : phone.trim());
    account.setPasswordHash(null);
    account.setRole(Account.ROLE_STAFF);
    account.setStatus(Account.STATUS_PENDING_ACTIVATION);
    account.setActivatedAt(null);
    account.setCreatedAt(now);
    account.setUpdatedAt(now);
    account.setCreatedBy(actorId);
    account.setUpdatedBy(actorId);

    Account saved;
    try {
      saved = accountRepository.saveAndFlush(account);
    } catch (DataIntegrityViolationException e) {
      throw new AccountConflictException("An account already exists for the normalized email.");
    }

    AccountStatusEvent statusEvent = new AccountStatusEvent();
    statusEvent.setAccountId(saved.getId());
    statusEvent.setFromStatus(null);
    statusEvent.setToStatus(Account.STATUS_PENDING_ACTIVATION);
    statusEvent.setReason("Staff account issued by administrator");
    statusEvent.setChangedAt(now);
    statusEvent.setChangedByAccountId(actorId);
    accountStatusEventRepository.save(statusEvent);

    String rawToken = activationTokenService.createToken(saved.getId(), actorId);

    // The raw token is held only in memory and published after transaction commit,
    // so a mail failure can never roll back account/token creation (ADR-012).
    AccountCreatedEvent delivery = publishAfterCommit(saved.getId(), saved.getEmail(), rawToken);
    log.info("Staff account issued for email={} by actorId={}", saved.getEmail(), actorId);
    // Delivery outcome is reported asynchronously by the post-commit listener (ADR-012);
    // the synchronous contract response cannot know it, so we only log it server-side.
    return new IssueResult(saved, delivery);
  }

  public IssueResult sendReplacementActivationLink(UUID accountId, UUID actorId) {
    Account account = accountRepository.findLockedById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));

    if (!Account.STATUS_PENDING_ACTIVATION.equals(account.getStatus())) {
      throw new AccountConflictException("A replacement activation link can only be sent for a pending account.");
    }

    String rawToken = activationTokenService.createReplacementToken(account.getId(), actorId);
    AccountCreatedEvent delivery = publishAfterCommit(account.getId(), account.getEmail(), rawToken);
    log.info("Replacement activation link issued for email={} by actorId={}", account.getEmail(), actorId);
    return new IssueResult(account, delivery);
  }

  @Transactional(readOnly = true)
  public Page<Account> listAccounts(String status, Pageable pageable) {
    if (status == null || status.isBlank()) {
      return accountRepository.findAll(pageable);
    }
    return accountRepository.findAllByStatus(status.trim().toUpperCase(), pageable);
  }

  public Account disableStaffAccount(UUID accountId, String reason, UUID actorId) {
    if (reason == null || reason.isBlank()) {
      throw new AccountConflictException("A reason is required to disable an account.");
    }
    Account account = accountRepository.findLockedById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));
    if (Account.ROLE_ADMIN.equals(account.getRole())) {
      throw new AccountConflictException("The initial administrator cannot be disabled.");
    }
    if (!Account.STATUS_ACTIVE.equals(account.getStatus())) {
      throw new AccountConflictException("Only an ACTIVE account can be disabled.");
    }

    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    String fromStatus = account.getStatus();
    account.setStatus(Account.STATUS_DISABLED);
    account.setUpdatedAt(now);
    account.setUpdatedBy(actorId);
    Account saved = accountRepository.save(account);

    AccountStatusEvent statusEvent = new AccountStatusEvent();
    statusEvent.setAccountId(saved.getId());
    statusEvent.setFromStatus(fromStatus);
    statusEvent.setToStatus(Account.STATUS_DISABLED);
    statusEvent.setReason(reason.trim());
    statusEvent.setChangedAt(now);
    statusEvent.setChangedByAccountId(actorId);
    accountStatusEventRepository.save(statusEvent);

    refreshSessionService.revokeAllForAccount(saved.getId(), RefreshSessionService.REASON_ACCOUNT_DISABLED);
    return saved;
  }

  public Account restoreStaffAccount(UUID accountId, String reason, UUID actorId) {
    if (reason == null || reason.isBlank()) {
      throw new AccountConflictException("A reason is required to restore an account.");
    }
    Account account = accountRepository.findLockedById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));
    if (!Account.STATUS_DISABLED.equals(account.getStatus())) {
      throw new AccountConflictException("Only a DISABLED account can be restored.");
    }

    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    String fromStatus = account.getStatus();
    account.setStatus(Account.STATUS_ACTIVE);
    account.setUpdatedAt(now);
    account.setUpdatedBy(actorId);
    Account saved = accountRepository.save(account);

    AccountStatusEvent statusEvent = new AccountStatusEvent();
    statusEvent.setAccountId(saved.getId());
    statusEvent.setFromStatus(fromStatus);
    statusEvent.setToStatus(Account.STATUS_ACTIVE);
    statusEvent.setReason(reason.trim());
    statusEvent.setChangedAt(now);
    statusEvent.setChangedByAccountId(actorId);
    accountStatusEventRepository.save(statusEvent);

    return saved;
  }

  private AccountCreatedEvent publishAfterCommit(UUID accountId, String email, String rawToken) {
    AccountCreatedEvent event = new AccountCreatedEvent(accountId, email, rawToken);
    org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
        new org.springframework.transaction.support.TransactionSynchronization() {
          @Override
          public void afterCommit() {
            eventPublisher.publishEvent(event);
          }
        });
    return event;
  }
}
