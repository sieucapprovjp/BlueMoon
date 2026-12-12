package vn.bluemoon.activation.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.bluemoon.activation.entity.ActivationToken;
import vn.bluemoon.activation.repository.ActivationTokenRepository;

@Service
public class ActivationTokenService {

  private final ActivationTokenRepository activationTokenRepository;

  @Value("${app.activation.token.ttl-hours:24}")
  private long tokenTtlHours;

  public ActivationTokenService(ActivationTokenRepository activationTokenRepository) {
    this.activationTokenRepository = activationTokenRepository;
  }

  public String createToken(UUID accountId, long validityMinutes) {
    // Generate a random token
    String rawToken = UUID.randomUUID().toString().replace("-", "") + System.currentTimeMillis();
    String tokenHash = hashToken(rawToken);

    Instant now = Instant.now();
    Instant expiresAt = now.plus(validityMinutes, ChronoUnit.MINUTES);

    ActivationToken token = new ActivationToken();
    token.setAccountId(accountId);
    token.setTokenHash(tokenHash.getBytes(StandardCharsets.UTF_8));
    token.setIssuedAt(now);
    token.setExpiresAt(expiresAt);
    token.setCreatedBy(accountId); // bootstrap uses its own ID

    activationTokenRepository.save(token);

    return rawToken;
  }

  public boolean validateAndConsumeToken(String rawToken, UUID accountId) {
    String tokenHash = hashToken(rawToken);
    return activationTokenRepository.findByTokenHashAndAccountId(tokenHash.getBytes(StandardCharsets.UTF_8), accountId)
        .map(token -> {
          if (token.getUsedAt() != null || token.getInvalidatedAt() != null) {
            return false; // already used or invalidated
          }
          if (token.getExpiresAt().isBefore(Instant.now())) {
            return false; // expired
          }
          // Mark as used
          token.setUsedAt(Instant.now());
          activationTokenRepository.save(token);
          return true;
        })
        .orElse(false);
  }

  private String hashToken(String rawToken) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
      StringBuilder hexString = new StringBuilder();
      for (byte b : hash) {
        String hex = Integer.toHexString(0xff & b);
        if (hex.length() == 1) {
          hexString.append('0');
        }
        hexString.append(hex);
      }
      return hexString.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 not available", e);
    }
  }
}