package vn.bluemoon.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.bluemoon.common.security.AuthenticatedAccount;
import vn.bluemoon.common.security.AuthenticatedResident;

/** Issues and verifies 30-minute HS256 access tokens (ADR-012). */
@Service
public class JwtService {
  public static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(30);
  private static final Logger LOG = LoggerFactory.getLogger(JwtService.class);
  private static final String ROLE_CLAIM = "role";
  private static final String SESSION_CLAIM = "sid";
  private static final String PRINCIPAL_TYPE_CLAIM = "principalType";

  private final SecretKey key;

  public JwtService(@Value("${app.auth.jwt-secret:}") String secret) {
    byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
    if (bytes.length < 32) {
      // Fail closed in meaning: an ephemeral key invalidates tokens on restart instead of using a guessable one.
      LOG.warn("APP_AUTH_JWT_SECRET is missing or shorter than 32 bytes; using an ephemeral signing key.");
      bytes = new byte[48];
      new SecureRandom().nextBytes(bytes);
    }
    this.key = Keys.hmacShaKeyFor(bytes);
  }

  public String issueAccessToken(UUID accountId, String role, UUID sessionId, Instant issuedAt) {
    return Jwts.builder()
        .subject(accountId.toString())
        .claim(PRINCIPAL_TYPE_CLAIM, "STAFF")
        .claim(ROLE_CLAIM, role)
        .claim(SESSION_CLAIM, sessionId.toString())
        .id(UUID.randomUUID().toString())
        .issuedAt(Date.from(issuedAt))
        .expiration(Date.from(issuedAt.plus(ACCESS_TOKEN_TTL)))
        .signWith(key)
        .compact();
  }

  public String issueResidentAccessToken(UUID residentAccountId, UUID sessionId, Instant issuedAt) {
    return Jwts.builder()
        .subject(residentAccountId.toString())
        .claim(PRINCIPAL_TYPE_CLAIM, "RESIDENT")
        .claim(ROLE_CLAIM, "RESIDENT")
        .claim(SESSION_CLAIM, sessionId.toString())
        .id(UUID.randomUUID().toString())
        .issuedAt(Date.from(issuedAt))
        .expiration(Date.from(issuedAt.plus(ACCESS_TOKEN_TTL)))
        .signWith(key)
        .compact();
  }

  public Optional<AuthenticatedAccount> verify(String token) {
    return verifiedClaims(token)
        .filter(claims -> "STAFF".equals(claims.get(PRINCIPAL_TYPE_CLAIM, String.class)))
        .flatMap(claims -> {
          String role = claims.get(ROLE_CLAIM, String.class);
          String session = claims.get(SESSION_CLAIM, String.class);
          if (role == null || session == null) {
            return Optional.empty();
          }
          return Optional.of(new AuthenticatedAccount(UUID.fromString(claims.getSubject()), role,
              UUID.fromString(session)));
        });
  }

  public Optional<AuthenticatedResident> verifyResident(String token) {
    return verifiedClaims(token)
        .filter(claims -> "RESIDENT".equals(claims.get(PRINCIPAL_TYPE_CLAIM, String.class))
            && "RESIDENT".equals(claims.get(ROLE_CLAIM, String.class)))
        .flatMap(claims -> {
          String session = claims.get(SESSION_CLAIM, String.class);
          return session == null ? Optional.empty()
              : Optional.of(new AuthenticatedResident(UUID.fromString(claims.getSubject()),
                  UUID.fromString(session)));
        });
  }

  private Optional<Claims> verifiedClaims(String token) {
    try {
      Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
      return Optional.of(claims);
    } catch (JwtException | IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
