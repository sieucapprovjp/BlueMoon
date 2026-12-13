package vn.bluemoon.auth.reset;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.auth.AuthException;
import vn.bluemoon.auth.PasswordPolicy;
import vn.bluemoon.auth.RefreshSessionRepository;

/** Self-service password reset (FR-AUTH-015, ADR-012). Callers send the email after this commits. */
@Service
public class PasswordResetService {

  /** A reset link to email; present only for an ACTIVE account. */
  public record ResetLink(String email, String rawToken) {}

  private final AccountRepository accounts;
  private final PasswordResetTokenRepository tokens;
  private final RefreshSessionRepository sessions;
  private final PasswordEncoder encoder;

  public PasswordResetService(AccountRepository accounts, PasswordResetTokenRepository tokens,
      RefreshSessionRepository sessions, PasswordEncoder encoder) {
    this.accounts = accounts;
    this.tokens = tokens;
    this.sessions = sessions;
    this.encoder = encoder;
  }

  /** Empty for unknown or non-ACTIVE accounts; callers must answer identically either way. */
  @Transactional
  public Optional<ResetLink> request(String email) {
    String normalized = Account.normalizeEmail(email);
    Optional<Account> found = normalized == null ? Optional.empty() : accounts.findByEmail(normalized);
    if (found.isEmpty()) {
      return Optional.empty();
    }
    // Lock first so two concurrent requests cannot both create an unresolved token.
    Account account = accounts.lockById(found.get().getId()).orElse(null);
    if (account == null || !Account.STATUS_ACTIVE.equals(account.getStatus())) {
      return Optional.empty();
    }
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    tokens.findUnresolvedByAccountId(account.getId()).ifPresent(old -> {
      old.setInvalidatedAt(now);
      tokens.saveAndFlush(old);
    });
    String raw = ActivationTokenService.generateSecureToken();
    PasswordResetToken token = new PasswordResetToken();
    token.setAccountId(account.getId());
    token.setTokenHash(ActivationTokenService.hashToken(raw));
    token.setIssuedAt(now);
    token.setExpiresAt(now.plus(24, ChronoUnit.HOURS));
    tokens.saveAndFlush(token);
    return Optional.of(new ResetLink(account.getEmail(), raw));
  }

  @Transactional
  public Account reset(String rawToken, String newPassword) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    PasswordResetToken token = tokens.lockByTokenHash(ActivationTokenService.hashToken(rawToken))
        .filter(t -> t.isUsable(now))
        .orElseThrow(PasswordResetService::invalidLink);
    Account account = accounts.lockById(token.getAccountId())
        .filter(a -> Account.STATUS_ACTIVE.equals(a.getStatus()))
        .orElseThrow(PasswordResetService::invalidLink);
    if (!PasswordPolicy.isValid(newPassword)) {
      throw new AuthException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED",
          "The password must have at least 8 characters with an uppercase letter, a lowercase letter, and a digit.");
    }
    token.setUsedAt(now);
    account.setPasswordHash(encoder.encode(newPassword));
    account.setUpdatedBy(account.getId());
    accounts.saveAndFlush(account);
    sessions.revokeAllForAccount(account.getId(), now, "PASSWORD_RESET");
    return account;
  }

  private static AuthException invalidLink() {
    return new AuthException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
        "The reset link is invalid or expired.");
  }
}
