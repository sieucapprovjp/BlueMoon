package vn.bluemoon.activation.service;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import vn.bluemoon.mail.AuthLinkBuilder;

/**
 * Sends activation and password-reset emails via SMTP (Gmail in deployed environments,
 * local capture such as Mailpit locally — ADR-012). When {@code app.mail.enabled=false}
 * (default in CI/tests) this adapter only logs a secret-free warning and returns false,
 * matching the post-commit "sent/failed" reporting of ADR-012 point 4.
 */
@Component
@ConditionalOnProperty(prefix = "app.mail", name = "enabled", havingValue = "true")
public class SmtpActivationEmailAdapter implements ActivationEmailAdapter, PasswordResetEmailAdapter {

  private static final Logger log = LoggerFactory.getLogger(SmtpActivationEmailAdapter.class);

  private final JavaMailSender mailSender;
  private final AuthLinkBuilder links;
  private final String from;

  public SmtpActivationEmailAdapter(
      JavaMailSender mailSender,
      AuthLinkBuilder links,
      @Value("${app.mail.from:BlueMoon <no-reply@bluemoon.local>}") String from) {
    this.mailSender = mailSender;
    this.links = links;
    this.from = from;
  }

  @Override
  public boolean sendActivationEmail(UUID accountId, String email, String activationToken) {
    if (activationToken == null || activationToken.isBlank() || email == null || email.isBlank()) {
      log.warn("Activation email not sent to email={} for accountId={}: missing token or recipient", email, accountId);
      return false;
    }
    try {
      String url = links.activationLink(accountId, activationToken);
      SimpleMailMessage message = new SimpleMailMessage();
      message.setFrom(from);
      message.setTo(email);
      message.setSubject("BlueMoon: Activate your account");
      message.setText("Welcome to BlueMoon.\n\nActivate your account within 24 hours:\n" + url
          + "\n\nIf you did not expect this email, you can ignore it.");
      mailSender.send(message);
      log.info("Activation email sent to email={} for accountId={}", email, accountId);
      return true;
    } catch (RuntimeException e) {
      // Never log credentials, the raw token, or the activation URL (ADR-006).
      log.warn("Activation email failed for email={} for accountId={}; the account remains pending activation",
          email, accountId);
      return false;
    }
  }

  @Override
  public boolean sendPasswordResetEmail(UUID accountId, String email, String resetToken) {
    if (resetToken == null || resetToken.isBlank() || email == null || email.isBlank()) {
      log.warn("Password reset email not sent to email={} for accountId={}: missing token or recipient", email, accountId);
      return false;
    }
    try {
      String url = links.resetLink(resetToken);
      SimpleMailMessage message = new SimpleMailMessage();
      message.setFrom(from);
      message.setTo(email);
      message.setSubject("BlueMoon: Reset your password");
      message.setText("A password reset was requested for your BlueMoon account.\n\n"
          + "Set a new password within 24 hours:\n" + url
          + "\n\nIf you did not request this, you can ignore this email; your password will not change.");
      mailSender.send(message);
      log.info("Password reset email sent to email={} for accountId={}", email, accountId);
      return true;
    } catch (RuntimeException e) {
      log.warn("Password reset email failed for email={} for accountId={}", email, accountId);
      return false;
    }
  }
}
