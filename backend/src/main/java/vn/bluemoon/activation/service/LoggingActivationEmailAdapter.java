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
  public boolean sendActivationEmail(UUID accountId, String email, String activationToken) {
    // Email delivery is not wired yet (FR-AUTH-007). Never log the raw token or activation URL (ADR-006).
    log.warn("Activation email not sent to email={} for accountId={}: email delivery is not configured",
        email, accountId);
    return false;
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
