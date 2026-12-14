package vn.bluemoon.mail;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Builds the frontend links that emails carry. Paths must match `features/auth/routes.tsx`. */
@Component
public class AuthLinkBuilder {

  private final String frontendOrigin;

  public AuthLinkBuilder(@Value("${FRONTEND_ORIGIN}") String frontendOrigin) {
    this.frontendOrigin =
        frontendOrigin.endsWith("/") ? frontendOrigin.substring(0, frontendOrigin.length() - 1) : frontendOrigin;
  }

  /** `/activate?accountId=<uuid>&token=<token>`, the format the activation page reads. */
  public String activationLink(UUID accountId, String token) {
    return frontendOrigin + "/activate?accountId=" + accountId + "&token=" + encode(token);
  }

  public String residentActivationLink(UUID accountId, String token) {
    return frontendOrigin + "/resident/activate?accountId=" + accountId + "&token=" + encode(token);
  }

  /** `/reset-password?token=<token>`; the token alone identifies the account (resetPassword contract). */
  public String resetLink(String token) {
    return frontendOrigin + "/reset-password?token=" + encode(token);
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }
}
