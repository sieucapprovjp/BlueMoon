package vn.bluemoon.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.auth.entity.RefreshSession;
import vn.bluemoon.auth.exception.InvalidTokenException;
import vn.bluemoon.auth.exception.ReuseDetectedException;
import vn.bluemoon.auth.repository.RefreshSessionRepository;

/**
 * Rotating refresh sessions (ADR-009, ADR-012): 30-day sliding expiry from last use,
 * rotation on every refresh, and reuse of a rotated token revokes the whole token family.
 */
@Service
public class RefreshSessionService {

  private static final Logger log = LoggerFactory.getLogger(RefreshSessionService.class);
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  public static final String REASON_ROTATED = "ROTATED";
  public static final String REASON_REUSE_DETECTED = "REUSE_DETECTED";
  public static final String REASON_LOGOUT = "LOGOUT";
  public static final String REASON_ACCOUNT_DISABLED = "ACCOUNT_DISABLED";
  public static final String REASON_PASSWORD_CHANGED = "PASSWORD_CHANGED";
  public static final String REASON_PASSWORD_RESET = "PASSWORD_RESET";

  private final RefreshSessionRepository refreshSessionRepository;
  private final Duration refreshTtl;

  public RefreshSessionService(
      RefreshSessionRepository refreshSessionRepository,
      @Value("${app.jwt.refresh-days:30}") long refreshDays) {
    this.refreshSessionRepository = refreshSessionRepository;
    this.refreshTtl = Duration.ofDays(refreshDays);
  }

  public record IssuedRefresh(String rawToken, RefreshSession session) {}

  @Transactional
  public IssuedRefresh createSession(UUID accountId) {
    String rawToken = generateSecureToken();
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

    RefreshSession session = new RefreshSession();
    session.setAccountId(accountId);
    session.setTokenFamilyId(UUID.randomUUID());
    session.setTokenHash(hashToken(rawToken));
    session.setRotatedFromId(null);
    session.setIssuedAt(now);
    session.setExpiresAt(now.plus(refreshTtl));
    session.setLastUsedAt(now);

    RefreshSession saved = refreshSessionRepository.saveAndFlush(session);
    return new IssuedRefresh(rawToken, saved);
  }

  /**
   * Validates the presented refresh token, rotates it, and returns the new session.
   * Presenting an already-rotated (revoked with {@code ROTATED}) token is treated as theft:
   * the entire token family is revoked.
   */
  @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,
      noRollbackFor = ReuseDetectedException.class)
  public IssuedRefresh rotate(String rawToken) {
    if (rawToken == null || rawToken.isBlank()) {
      throw new InvalidTokenException("Refresh token is missing.");
    }
    byte[] hash = hashToken(rawToken);
    RefreshSession current = refreshSessionRepository.findLockedByTokenHash(hash)
        .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid."));

    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

    if (current.isRevoked()) {
      if (REASON_ROTATED.equals(current.getRevocationReason())) {
        revokeFamily(current.getTokenFamilyId(), REASON_REUSE_DETECTED, now);
        log.warn("Refresh token reuse detected for accountId={} familyId={}; family revoked",
            current.getAccountId(), current.getTokenFamilyId());
        throw new ReuseDetectedException();
      }
      throw new InvalidTokenException("Refresh token has been revoked.");
    }

    if (current.isExpired(now)) {
      throw new InvalidTokenException("Refresh token has expired.");
    }

    current.setLastUsedAt(now);
    current.setRevokedAt(now);
    current.setRevocationReason(REASON_ROTATED);
    refreshSessionRepository.saveAndFlush(current);

    String newRawToken = generateSecureToken();
    RefreshSession next = new RefreshSession();
    next.setAccountId(current.getAccountId());
    next.setTokenFamilyId(current.getTokenFamilyId());
    next.setTokenHash(hashToken(newRawToken));
    next.setRotatedFromId(current.getId());
    next.setIssuedAt(now);
    // Sliding window (ADR-012): each successful refresh extends validity by the full TTL.
    next.setExpiresAt(now.plus(refreshTtl));
    next.setLastUsedAt(now);

    try {
      RefreshSession saved = refreshSessionRepository.saveAndFlush(next);
      return new IssuedRefresh(newRawToken, saved);
    } catch (DataIntegrityViolationException e) {
      // Unique hash collision is cryptographically negligible; surface as an invalid token.
      throw new InvalidTokenException("Refresh token could not be rotated.");
    }
  }

  @Transactional
  public void revokeSession(UUID sessionId, String reason) {
    if (sessionId == null) {
      return;
    }
    refreshSessionRepository.findById(sessionId).ifPresent(session -> {
      if (!session.isRevoked()) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        session.setRevokedAt(now);
        session.setRevocationReason(reason);
        refreshSessionRepository.save(session);
      }
    });
  }

  @Transactional
  public void revokeAllForAccount(UUID accountId, String reason) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    List<RefreshSession> active = refreshSessionRepository.findActiveByAccountId(accountId);
    for (RefreshSession session : active) {
      session.setRevokedAt(now);
      session.setRevocationReason(reason);
      refreshSessionRepository.save(session);
    }
  }

  @Transactional
  public void revokeAllForAccountExcept(UUID accountId, UUID exceptSessionId, String reason) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    List<RefreshSession> active = refreshSessionRepository.findActiveByAccountId(accountId);
    for (RefreshSession session : active) {
      if (exceptSessionId != null && exceptSessionId.equals(session.getId())) {
        continue;
      }
      session.setRevokedAt(now);
      session.setRevocationReason(reason);
      refreshSessionRepository.save(session);
    }
  }

  @Transactional(readOnly = true)
  public boolean isSessionActive(UUID sessionId) {
    if (sessionId == null) {
      return false;
    }
    return refreshSessionRepository.findById(sessionId)
        .map(session -> session.isUsable(Instant.now()))
        .orElse(false);
  }

  private void revokeFamily(UUID tokenFamilyId, String reason, Instant now) {
    List<RefreshSession> family = refreshSessionRepository.findByTokenFamilyId(tokenFamilyId);
    for (RefreshSession session : family) {
      if (!session.isRevoked()) {
        session.setRevokedAt(now);
        session.setRevocationReason(reason);
        refreshSessionRepository.save(session);
      }
    }
  }

  public static String generateSecureToken() {
    byte[] bytes = new byte[32];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  public static byte[] hashToken(String rawToken) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 algorithm not available", e);
    }
  }
}
