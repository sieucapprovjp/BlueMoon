package vn.bluemoon.activation.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LoggingActivationEmailAdapter implements ActivationEmailAdapter {

  private static final Logger log = LoggerFactory.getLogger(LoggingActivationEmailAdapter.class);

  private final String frontendOrigin;

  public LoggingActivationEmailAdapter(
      @Value("${FRONTEND_ORIGIN:http://localhost:5173}") String frontendOrigin) {
    this.frontendOrigin = frontendOrigin;
  }

  @Override
  public void sendActivationEmail(UUID accountId, String email, String activationToken) {
    // Build frontend activation URL without logging the raw token or secret credentials (ADR-006).
    String activationUrl = buildActivationUrl(activationToken);
    if (activationUrl.isEmpty()) {
      log.warn("Skipped activation email for accountId={}: empty activation URL", accountId);
      return;
    }
    log.info("Activation email dispatched to email={} for accountId={}", email, accountId);
  }

  String buildActivationUrl(String activationToken) {
    if (activationToken == null || activationToken.isBlank()) {
      return "";
    }
    String base = frontendOrigin != null && frontendOrigin.endsWith("/")
        ? frontendOrigin.substring(0, frontendOrigin.length() - 1)
        : frontendOrigin;
    return base + "/activate?token=" + URLEncoder.encode(activationToken, StandardCharsets.UTF_8);
  }
}
