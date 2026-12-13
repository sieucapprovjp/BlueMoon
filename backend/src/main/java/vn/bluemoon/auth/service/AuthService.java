package vn.bluemoon.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.exception.AccountNotFoundException;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.entity.ActivationToken;
import vn.bluemoon.activation.repository.ActivationTokenRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.activation.service.PasswordResetEmailAdapter;
import vn.bluemoon.auth.exception.AccountConflictException;
import vn.bluemoon.auth.exception.InvalidCredentialsException;
import vn.bluemoon.auth.exception.InvalidPasswordException;
import vn.bluemoon.auth.exception.InvalidTokenException;

/**
 * Authentication core (ADR-005/009/012): activation, login, rotation-based refresh,
 * logout, self profile/password, and anti-enumeration password reset.
 * Raw passwords and raw tokens are never logged or persisted.
 */
@Service
@Transactional
public class AuthService {

  private static final Logger log = LoggerFactory.getLogger(AuthService.class);

  private final AccountRepository accountRepository;
  private final AccountStatusEventRepository accountStatusEventRepository;
  private final ActivationTokenRepository activationTokenRepository;
  private final ActivationTokenService activationTokenService;
  private final PasswordResetEmailAdapter passwordResetEmailAdapter;
  private final PasswordEncoder passwordEncoder;
  private final PasswordPolicy passwordPolicy;
  private final JwtService jwtService;
  private final RefreshSessionService refreshSessionService;
  private final Clock clock;

  private final int resetRequestsPerMinute;
  private final Map<String, WindowCounter> resetCounters = new ConcurrentHashMap<>();

  public AuthService(
      AccountRepository accountRepository,
      AccountStatusEventRepository accountStatusEventRepository,
      ActivationTokenRepository activationTokenRepository,
      ActivationTokenService activationTokenService,
      PasswordResetEmailAdapter passwordResetEmailAdapter,
      PasswordEncoder passwordEncoder,
      PasswordPolicy passwordPolicy,
      JwtService jwtService,
      RefreshSessionService refreshSessionService,
      @Value("${app.auth.password-reset-requests-per-minute:5}") int resetRequestsPerMinute) {
    this.accountRepository = accountRepository;
    this.accountStatusEventRepository = accountStatusEventRepository;
    this.activationTokenRepository = activationTokenRepository;
    this.activationTokenService = activationTokenService;
    this.passwordResetEmailAdapter = passwordResetEmailAdapter;
    this.passwordEncoder = passwordEncoder;
    this.passwordPolicy = passwordPolicy;
    this.jwtService = jwtService;
    this.refreshSessionService = refreshSessionService;
    this.resetRequestsPerMinute = resetRequestsPerMinute;
    this.clock = Clock.systemUTC();
  }

  AuthService(
      AccountRepository accountRepository,
      AccountStatusEventRepository accountStatusEventRepository,
      ActivationTokenRepository activationTokenRepository,
      ActivationTokenService activationTokenService,
      PasswordResetEmailAdapter passwordResetEmailAdapter,
      PasswordEncoder passwordEncoder,
      PasswordPolicy passwordPolicy,
      JwtService jwtService,
      RefreshSessionService refreshSessionService,
      int resetRequestsPerMinute,
      Clock clock) {
    this.accountRepository = accountRepository;
    this.accountStatusEventRepository = accountStatusEventRepository;
    this.activationTokenRepository = activationTokenRepository;
    this.activationTokenService = activationTokenService;
    this.passwordResetEmailAdapter = passwordResetEmailAdapter;
    this.passwordEncoder = passwordEncoder;
    this.passwordPolicy = passwordPolicy;
    this.jwtService = jwtService;
    this.refreshSessionService = refreshSessionService;
    this.resetRequestsPerMinute = resetRequestsPerMinute;
    this.clock = clock;
  }

  public record TokenPair(
      String accessToken,
      String refreshToken,
      Instant accessTokenExpiresAt,
      Instant refreshTokenExpiresAt) {}

  // ---------------------------------------------------------------- activation

  public Account activateAccount(UUID accountId, String rawToken, String newPassword) {
    passwordPolicy.validate(newPassword);

    Account account = accountRepository.findLockedById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));

    if (!Account.STATUS_PENDING_ACTIVATION.equals(account.getStatus())) {
      throw new AccountConflictException("The account is already activated or disabled.");
    }

    if (rawToken == null || rawToken.isBlank()) {
      throw new InvalidTokenException("Activation token is invalid or expired.");
    }
    byte[] hash = ActivationTokenService.hashToken(rawToken);
    ActivationToken token = activationTokenRepository.findByTokenHashAndAccountId(hash, accountId)
        .orElseThrow(() -> new InvalidTokenException("Activation token is invalid or expired."));

    Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    if (token.getUsedAt() != null || token.getInvalidatedAt() != null || !token.getExpiresAt().isAfter(now)) {
      throw new InvalidTokenException("Activation token is invalid or expired.");
    }

    String fromStatus = account.getStatus();
    account.setPasswordHash(passwordEncoder.encode(newPassword));
    account.setStatus(Account.STATUS_ACTIVE);
    account.setActivatedAt(now);
    account.setUpdatedAt(now);
    Account saved = accountRepository.save(account);

    token.setUsedAt(now);
    activationTokenRepository.save(token);

    AccountStatusEvent statusEvent = new AccountStatusEvent();
    statusEvent.setAccountId(saved.getId());
    statusEvent.setFromStatus(fromStatus);
    statusEvent.setToStatus(Account.STATUS_ACTIVE);
    statusEvent.setReason("Account activated via emailed link");
    statusEvent.setChangedAt(now);
    statusEvent.setChangedByAccountId(null);
    accountStatusEventRepository.save(statusEvent);

    log.info("Account activated for accountId={}", saved.getId());
    return saved;
  }

  // ---------------------------------------------------------------- login / refresh / logout

  public TokenPair login(String email, String password) {
    String normalizedEmail = Account.normalizeEmail(email);
    if (normalizedEmail == null || password == null || password.isBlank()) {
      throw new InvalidCredentialsException();
    }
    Account account = accountRepository.findByEmailIgnoreCase(normalizedEmail)
        .orElseThrow(InvalidCredentialsException::new);

    if (!Account.STATUS_ACTIVE.equals(account.getStatus())
        || account.getPasswordHash() == null
        || !passwordEncoder.matches(password, account.getPasswordHash())) {
      throw new InvalidCredentialsException();
    }

    return issueTokenPair(account);
  }

  public TokenPair refresh(String rawRefreshToken) {
    RefreshSessionService.IssuedRefresh rotated = refreshSessionService.rotate(rawRefreshToken);
    Account account = accountRepository.findById(rotated.session().getAccountId())
        .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid."));
    if (!Account.STATUS_ACTIVE.equals(account.getStatus())) {
      refreshSessionService.revokeAllForAccount(account.getId(), RefreshSessionService.REASON_ACCOUNT_DISABLED);
      throw new InvalidTokenException("Refresh token is invalid.");
    }
    JwtService.IssuedToken access = jwtService.issueAccessToken(
        account.getId(), account.getRole(), rotated.session().getId());
    return new TokenPair(
        access.token(), rotated.rawToken(), access.expiresAt(), rotated.session().getExpiresAt());
  }

  public void logout(UUID accountId, UUID sessionId) {
    refreshSessionService.revokeSession(sessionId, RefreshSessionService.REASON_LOGOUT);
  }

  // ---------------------------------------------------------------- self service

  @Transactional(readOnly = true)
  public Account getCurrentAccount(UUID accountId) {
    return accountRepository.findById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));
  }

  public Account updateMyProfile(UUID accountId, String fullName, String phone) {
    Account account = accountRepository.findLockedById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));
    String resolvedFullName = fullName == null ? "" : fullName.trim();
    if (resolvedFullName.isEmpty()) {
      throw new AccountConflictException("Full name must not be blank.");
    }
    account.setFullName(resolvedFullName);
    account.setPhone(phone == null || phone.isBlank() ? null : phone.trim());
    account.setUpdatedAt(Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
    account.setUpdatedBy(accountId);
    return accountRepository.save(account);
  }

  public Account changeMyPassword(UUID accountId, String currentPassword, String newPassword, UUID currentSessionId) {
    passwordPolicy.validate(newPassword);
    Account account = accountRepository.findLockedById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));

    if (account.getPasswordHash() == null
        || currentPassword == null
        || !passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
      throw new InvalidCredentialsException();
    }

    account.setPasswordHash(passwordEncoder.encode(newPassword));
    account.setUpdatedAt(Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
    account.setUpdatedBy(accountId);
    Account saved = accountRepository.save(account);

    refreshSessionService.revokeAllForAccountExcept(
        saved.getId(), currentSessionId, RefreshSessionService.REASON_PASSWORD_CHANGED);
    return saved;
  }

  // ---------------------------------------------------------------- password reset

  /**
   * Anti-enumeration (ADR-012): returns normally for every well-formed request, whether or
   * not the email belongs to an ACTIVE account. A reset link is emailed only for ACTIVE
   * accounts. Basic per-email throttling drops excess requests silently.
   */
  public void requestPasswordReset(String email) {
    String normalizedEmail = Account.normalizeEmail(email);
    if (normalizedEmail == null) {
      return;
    }
    if (!tryAcquireResetSlot(normalizedEmail)) {
      return;
    }

    Account account = accountRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
    if (account == null || !Account.STATUS_ACTIVE.equals(account.getStatus())) {
      return;
    }

    account = accountRepository.findLockedById(account.getId()).orElse(null);
    if (account == null || !Account.STATUS_ACTIVE.equals(account.getStatus())) {
      return;
    }

    String rawToken = activationTokenService.createPasswordResetToken(account.getId());
    // Post-commit delivery so a mail failure can never roll back token creation (ADR-012).
    final UUID accountId = account.getId();
    final String targetEmail = account.getEmail();
    org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
        new org.springframework.transaction.support.TransactionSynchronization() {
          @Override
          public void afterCommit() {
            passwordResetEmailAdapter.sendPasswordResetEmail(accountId, targetEmail, rawToken);
          }
        });
  }

  public Account resetPassword(String rawToken, String newPassword) {
    passwordPolicy.validate(newPassword);
    if (rawToken == null || rawToken.isBlank()) {
      throw new InvalidTokenException("Reset token is invalid or expired.");
    }
    byte[] hash = ActivationTokenService.hashToken(rawToken);
    ActivationToken token = activationTokenRepository.findByTokenHash(hash)
        .orElseThrow(() -> new InvalidTokenException("Reset token is invalid or expired."));

    Account account = accountRepository.findLockedById(token.getAccountId())
        .orElseThrow(() -> new InvalidTokenException("Reset token is invalid or expired."));
    token = activationTokenRepository.findLockedByTokenHash(hash)
        .orElseThrow(() -> new InvalidTokenException("Reset token is invalid or expired."));

    Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    if (!Account.STATUS_ACTIVE.equals(account.getStatus())
        || token.getUsedAt() != null
        || token.getInvalidatedAt() != null
        || !token.getExpiresAt().isAfter(now)) {
      throw new InvalidTokenException("Reset token is invalid or expired.");
    }

    account.setPasswordHash(passwordEncoder.encode(newPassword));
    account.setUpdatedAt(now);
    account.setUpdatedBy(account.getId());
    Account saved = accountRepository.save(account);

    token.setUsedAt(now);
    activationTokenRepository.save(token);

    refreshSessionService.revokeAllForAccount(saved.getId(), RefreshSessionService.REASON_PASSWORD_RESET);
    log.info("Password reset completed for accountId={}", saved.getId());
    return saved;
  }

  // ---------------------------------------------------------------- helpers

  private TokenPair issueTokenPair(Account account) {
    RefreshSessionService.IssuedRefresh issued = refreshSessionService.createSession(account.getId());
    JwtService.IssuedToken access = jwtService.issueAccessToken(
        account.getId(), account.getRole(), issued.session().getId());
    return new TokenPair(
        access.token(), issued.rawToken(), access.expiresAt(), issued.session().getExpiresAt());
  }

  private boolean tryAcquireResetSlot(String normalizedEmail) {
    Instant now = Instant.now(clock);
    WindowCounter counter = resetCounters.computeIfAbsent(normalizedEmail, key -> new WindowCounter(now));
    synchronized (counter) {
      if (Duration.between(counter.windowStart(), now).compareTo(Duration.ofMinutes(1)) >= 0) {
        counter.reset(now);
      }
      if (counter.count() >= resetRequestsPerMinute) {
        return false;
      }
      counter.increment();
      return true;
    }
  }

  private static final class WindowCounter {
    private Instant windowStart;
    private final AtomicInteger count = new AtomicInteger();

    WindowCounter(Instant windowStart) {
      this.windowStart = windowStart;
    }

    Instant windowStart() {
      return windowStart;
    }

    int count() {
      return count.get();
    }

    void increment() {
      count.incrementAndGet();
    }

    void reset(Instant now) {
      this.windowStart = now;
      this.count.set(0);
    }
  }
}
