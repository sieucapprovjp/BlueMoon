package vn.bluemoon.activation.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.activation.entity.ActivationToken;
import vn.bluemoon.activation.repository.ActivationTokenRepository;

@Service
@Transactional
public class ActivationTokenService {

  private static final SecureRandom SECURE_RANDOM = new SecureRandom();
  private final ActivationTokenRepository activationTokenRepository;

  public ActivationTokenService(ActivationTokenRepository activationTokenRepository) {
    this.activationTokenRepository = activationTokenRepository;
  }

  public String createToken(UUID accountId, UUID createdBy) {
    return createTokenInternal(accountId, createdBy, false);
  }

  public String createReplacementToken(UUID accountId, UUID createdBy) {
    return createTokenInternal(accountId, createdBy, true);
  }

  private String createTokenInternal(UUID accountId, UUID createdBy, boolean linkReplacement) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

    UUID replacementOfId = null;
    Optional<ActivationToken> currentUnresolved = activationTokenRepository.findUnresolvedByAccountId(accountId);
    if (currentUnresolved.isPresent()) {
      ActivationToken oldToken = currentUnresolved.get();
      oldToken.setInvalidatedAt(now);
      activationTokenRepository.saveAndFlush(oldToken);
      if (linkReplacement) {
        replacementOfId = oldToken.getId();
      }
    }

    String rawToken = generateSecureToken();
    byte[] tokenHash = hashToken(rawToken);

    ActivationToken token = new ActivationToken();
    token.setAccountId(accountId);
    token.setTokenHash(tokenHash);
    token.setIssuedAt(now);
    token.setExpiresAt(now.plus(24, ChronoUnit.HOURS));
    token.setReplacementOfId(replacementOfId);
    token.setCreatedBy(createdBy);

    activationTokenRepository.saveAndFlush(token);
    return rawToken;
  }

  /**
   * Creates a single-use 24-hour password-reset token. Reset tokens reuse the
   * {@code account_activation_token} table: a reset is only issued for ACTIVE accounts,
   * whose activation token is already used, so the one-unresolved-token-per-account
   * partial unique index cannot conflict. Issuing a new reset invalidates the previous one.
   */
  public String createPasswordResetToken(UUID accountId) {
    return createTokenInternal(accountId, null, false);
  }

  @Transactional(readOnly = true)
  public boolean isValidToken(String rawToken, UUID accountId) {
    if (rawToken == null || rawToken.isBlank() || accountId == null) {
      return false;
    }
    byte[] tokenHash = hashToken(rawToken);
    return activationTokenRepository.findByTokenHashAndAccountId(tokenHash, accountId)
        .map(token -> token.getUsedAt() == null
            && token.getInvalidatedAt() == null
            && token.getExpiresAt().isAfter(Instant.now()))
        .orElse(false);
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
