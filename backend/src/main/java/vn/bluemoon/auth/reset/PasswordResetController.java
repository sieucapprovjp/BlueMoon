package vn.bluemoon.auth.reset;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.auth.AccountResponse;

/** requestPasswordReset and resetPassword: both public; the emailed single-use token is the proof. */
@RestController
@RequestMapping("/api/v1/auth")
public class PasswordResetController {

  static final String NEUTRAL_MESSAGE =
      "If an active account exists for this email, password reset instructions have been sent.";

  private final PasswordResetService resets;
  private final PasswordResetMailer mailer;

  public PasswordResetController(PasswordResetService resets, PasswordResetMailer mailer) {
    this.resets = resets;
    this.mailer = mailer;
  }

  @PostMapping("/request-reset")
  public Map<String, String> requestReset(@Valid @RequestBody ResetRequest request) {
    resets.request(request.email).ifPresent(mailer::sendLater);
    return Map.of("message", NEUTRAL_MESSAGE);
  }

  @PostMapping("/reset")
  public AccountResponse reset(@Valid @RequestBody ResetPasswordRequest request) {
    return AccountResponse.from(resets.reset(request.token, request.newPassword));
  }
}
