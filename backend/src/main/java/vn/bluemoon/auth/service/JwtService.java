package vn.bluemoon.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.bluemoon.auth.exception.InvalidTokenException;

/** Issues and validates short-lived JWT access tokens (ADR-012: 30 minutes). */
@Service
public class JwtService {

  public static final String CLAIM_ROLE = "role";
  public static final String CLAIM_SESSION_ID = "sid";
  public static final String CLAIM_TOKEN_TYPE = "typ";

  private final SecretKey signingKey;
  private final String issuer;
  private final Duration accessTtl;

  public JwtService(
      @Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.issuer:bluemoon}") String issuer,
      @Value("${app.jwt.access-token-minutes:30}") long accessMinutes) {
    if (secret == null || secret.isBlank()) {
      throw new IllegalStateException("app.jwt.secret must be configured (env APP_JWT_SECRET)");
    }
    this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    this.issuer = issuer;
    this.accessTtl = Duration.ofMinutes(accessMinutes);
  }

  public record IssuedToken(String token, Instant expiresAt) {}

  public IssuedToken issueAccessToken(UUID accountId, String role, UUID refreshSessionId) {
    Instant now = Instant.now();
    Instant expiresAt = now.plus(accessTtl);
    String token = Jwts.builder()
        .issuer(issuer)
        .subject(accountId.toString())
        .claim(CLAIM_ROLE, role)
        .claim(CLAIM_SESSION_ID, refreshSessionId.toString())
        .claim(CLAIM_TOKEN_TYPE, "access")
        .issuedAt(Date.from(now))
        .expiration(Date.from(expiresAt))
        .signWith(signingKey)
        .compact();
    return new IssuedToken(token, expiresAt);
  }

  public Claims parseAndValidate(String token) {
    if (token == null || token.isBlank()) {
      throw new InvalidTokenException("Access token is missing.");
    }
    try {
      Claims claims = Jwts.parser()
          .verifyWith(signingKey)
          .requireIssuer(issuer)
          .build()
          .parseSignedClaims(token)
          .getPayload();
      if (!"access".equals(claims.get(CLAIM_TOKEN_TYPE, String.class))) {
        throw new InvalidTokenException("Access token type is invalid.");
      }
      return claims;
    } catch (JwtException | IllegalArgumentException e) {
      throw new InvalidTokenException("Access token is invalid or expired.");
    }
  }

  public UUID subjectAccountId(Claims claims) {
    try {
      return UUID.fromString(claims.getSubject());
    } catch (RuntimeException e) {
      throw new InvalidTokenException("Access token subject is invalid.");
    }
  }

  public UUID sessionId(Claims claims) {
    Object value = claims.get(CLAIM_SESSION_ID);
    if (value == null) {
      throw new InvalidTokenException("Access token is missing its session claim.");
    }
    try {
      return UUID.fromString(value.toString());
    } catch (RuntimeException e) {
      throw new InvalidTokenException("Access token session claim is invalid.");
    }
  }

  public String role(Claims claims) {
    Object value = claims.get(CLAIM_ROLE);
    return value == null ? null : value.toString();
  }

  public Duration accessTtl() {
    return accessTtl;
  }
}
