package vn.bluemoon.residentaccount;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.auth.JwtService;
import vn.bluemoon.auth.TokenPair;
import vn.bluemoon.residentaccount.ResidentAccountRepository.Credentials;
import vn.bluemoon.residentaccount.ResidentRefreshSessionRepository.Session;

@Service
public class ResidentAuthService {
  private static final Duration REFRESH_TTL = Duration.ofDays(30);
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final SecureRandom RANDOM = new SecureRandom();

  private final ResidentAccountRepository accounts;
  private final ResidentRefreshSessionRepository sessions;
  private final PasswordEncoder encoder;
  private final JwtService jwt;
  private final String dummyHash;

  public ResidentAuthService(ResidentAccountRepository accounts, ResidentRefreshSessionRepository sessions,
      PasswordEncoder encoder, JwtService jwt) {
    this.accounts = accounts;
    this.sessions = sessions;
    this.encoder = encoder;
    this.jwt = jwt;
    this.dummyHash = encoder.encode("dummy-password-for-timing");
  }

  @Transactional
  public TokenPair login(String email, String password) {
    Optional<Credentials> found = accounts.findCredentials(Account.normalizeEmail(email), today());
    String hash = found.map(Credentials::passwordHash).filter(value -> value != null).orElse(dummyHash);
    boolean matches = encoder.matches(password, hash);
    Credentials account = found.filter(value -> matches && "ACTIVE".equals(value.status()))
        .filter(value -> accounts.isActiveAccount(value.id(), today()))
        .orElseThrow(ResidentAuthService::invalidCredentials);
    return openSession(account.id(), UUID.randomUUID(), null, Instant.now());
  }

  @Transactional
  public Optional<TokenPair> refresh(String rawToken) {
    Instant now = Instant.now();
    Optional<Session> found = sessions.lockByTokenHash(ActivationTokenService.hashToken(rawToken));
    if (found.isEmpty()) return Optional.empty();
    Session session = found.get();
    if (session.revokedAt() != null) {
      sessions.revokeFamily(session.tokenFamilyId(), now, "REUSE_DETECTED");
      return Optional.empty();
    }
    if (!session.expiresAt().isAfter(now)
        || !accounts.isActiveAccount(session.residentAccountId(), today())) {
      sessions.revokeFamily(session.tokenFamilyId(), now, "EXPIRED_OR_INACTIVE");
      return Optional.empty();
    }
    sessions.markRotated(session.id(), now);
    return Optional.of(openSession(session.residentAccountId(), session.tokenFamilyId(), session.id(), now));
  }

  @Transactional
  public void logout(UUID accountId, UUID familyId) {
    if (!sessions.hasActiveFamily(accountId, familyId)) {
      throw new ResidentAccountException(HttpStatus.FORBIDDEN, "SESSION_REVOKED",
          "The session is already revoked.");
    }
    sessions.revokeFamily(familyId, Instant.now(), "LOGOUT");
  }

  private TokenPair openSession(UUID accountId, UUID familyId, UUID rotatedFrom, Instant now) {
    Instant issuedAt = now.truncatedTo(ChronoUnit.MICROS);
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    Instant expiresAt = issuedAt.plus(REFRESH_TTL);
    sessions.insert(accountId, familyId, ActivationTokenService.hashToken(rawToken), rotatedFrom, issuedAt, expiresAt);
    String accessToken = jwt.issueResidentAccessToken(accountId, familyId, issuedAt);
    return new TokenPair(accessToken, rawToken, issuedAt.plus(JwtService.ACCESS_TOKEN_TTL), expiresAt);
  }

  private static LocalDate today() {
    return LocalDate.now(BUILDING_ZONE);
  }

  private static ResidentAccountException invalidCredentials() {
    return new ResidentAccountException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
        "Invalid email or password.");
  }
}
