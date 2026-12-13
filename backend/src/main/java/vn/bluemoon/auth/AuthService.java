package vn.bluemoon.auth;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.activation.service.ActivationTokenService;

/** Login, rotating refresh sessions with reuse detection, and logout (ADR-009, ADR-012). */
@Service
public class AuthService {
  static final Duration REFRESH_TTL = Duration.ofDays(30);
  private static final SecureRandom RANDOM = new SecureRandom();

  private final AccountRepository accounts;
  private final RefreshSessionRepository sessions;
  private final PasswordEncoder encoder;
  private final JwtService jwt;
  private final String dummyHash;

  public AuthService(AccountRepository accounts, RefreshSessionRepository sessions, PasswordEncoder encoder,
      JwtService jwt) {
    this.accounts = accounts;
    this.sessions = sessions;
    this.encoder = encoder;
    this.jwt = jwt;
    this.dummyHash = encoder.encode("dummy-password-for-timing");
  }

  @Transactional
  public TokenPair login(String email, String password) {
    Optional<Account> found = accounts.findByEmail(Account.normalizeEmail(email));
    String hash = found.map(Account::getPasswordHash).orElse(dummyHash);
    boolean matches = hash != null && encoder.matches(password, hash);
    Account account = found.filter(a -> matches && Account.STATUS_ACTIVE.equals(a.getStatus()))
        .orElseThrow(AuthService::invalidCredentials);
    return openSession(account, UUID.randomUUID(), null, Instant.now());
  }

  /** Returns empty on any failure so that a reuse-detection revocation still commits. */
  @Transactional
  public Optional<TokenPair> refresh(String rawToken) {
    Instant now = Instant.now();
    Optional<RefreshSession> found = sessions.findByTokenHash(ActivationTokenService.hashToken(rawToken));
    if (found.isEmpty()) {
      return Optional.empty();
    }
    RefreshSession session = found.get();
    if (session.getRevokedAt() != null) {
      sessions.revokeFamily(session.getTokenFamilyId(), now, "REUSE_DETECTED");
      return Optional.empty();
    }
    Optional<Account> account = accounts.findById(session.getAccountId())
        .filter(a -> Account.STATUS_ACTIVE.equals(a.getStatus()));
    if (!session.getExpiresAt().isAfter(now) || account.isEmpty()) {
      session.revoke(now, "EXPIRED_OR_INACTIVE");
      return Optional.empty();
    }
    session.setLastUsedAt(now);
    session.revoke(now, "ROTATED");
    sessions.saveAndFlush(session);
    return Optional.of(openSession(account.get(), session.getTokenFamilyId(), session.getId(), now));
  }

  @Transactional
  public void logout(UUID accountId, UUID familyId) {
    boolean owned = sessions.findActiveByFamily(familyId).stream()
        .anyMatch(s -> s.getAccountId().equals(accountId));
    if (!owned) {
      throw new AuthException(HttpStatus.FORBIDDEN, "SESSION_REVOKED", "The session is already revoked.");
    }
    sessions.revokeFamily(familyId, Instant.now(), "LOGOUT");
  }

  private TokenPair openSession(Account account, UUID familyId, UUID rotatedFrom, Instant now) {
    Instant issuedAt = now.truncatedTo(ChronoUnit.MICROS);
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    RefreshSession session = new RefreshSession();
    session.setAccountId(account.getId());
    session.setTokenFamilyId(familyId);
    session.setTokenHash(ActivationTokenService.hashToken(raw));
    session.setRotatedFromId(rotatedFrom);
    session.setIssuedAt(issuedAt);
    session.setExpiresAt(issuedAt.plus(REFRESH_TTL));
    sessions.saveAndFlush(session);
    String access = jwt.issueAccessToken(account.getId(), account.getRole(), familyId, issuedAt);
    return new TokenPair(access, raw, issuedAt.plus(JwtService.ACCESS_TOKEN_TTL), session.getExpiresAt());
  }

  private static AuthException invalidCredentials() {
    return new AuthException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Invalid email or password.");
  }
}
