package vn.bluemoon.auth;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;

/** Operations a signed-in user performs on their own account (FR-AUTH-003, 011, 013). */
@Service
public class AccountSelfService {

  private final AccountRepository accounts;
  private final RefreshSessionRepository sessions;
  private final PasswordEncoder encoder;

  public AccountSelfService(AccountRepository accounts, RefreshSessionRepository sessions,
      PasswordEncoder encoder) {
    this.accounts = accounts;
    this.sessions = sessions;
    this.encoder = encoder;
  }

  @Transactional
  public Account updateProfile(UUID accountId, String fullName, String phone) {
    Account account = load(accountId);
    account.setFullName(fullName);
    account.setPhone(phone == null || phone.isBlank() ? null : phone.trim());
    account.setUpdatedBy(accountId);
    return accounts.saveAndFlush(account);
  }

  /** Changes the password and ends every session except the caller's current token family. */
  @Transactional
  public Account changePassword(UUID accountId, UUID currentFamilyId, String currentPassword, String newPassword) {
    Account account = load(accountId);
    // 422, not 401: a 401 would make the client treat a typo as an expired session.
    if (account.getPasswordHash() == null || !encoder.matches(currentPassword, account.getPasswordHash())) {
      throw new AuthException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED",
          "The current password is incorrect.");
    }
    if (!PasswordPolicy.isValid(newPassword)) {
      throw new AuthException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED",
          "The password must have at least 8 characters with an uppercase letter, a lowercase letter, and a digit.");
    }
    account.setPasswordHash(encoder.encode(newPassword));
    account.setUpdatedBy(accountId);
    accounts.saveAndFlush(account);
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    sessions.revokeOtherFamilies(accountId, currentFamilyId, now, "PASSWORD_CHANGED");
    return account;
  }

  private Account load(UUID accountId) {
    return accounts.lockById(accountId)
        .filter(a -> Account.STATUS_ACTIVE.equals(a.getStatus()))
        .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
            "Authentication is required."));
  }
}
