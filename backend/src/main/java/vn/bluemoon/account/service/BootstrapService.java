package vn.bluemoon.account.service;

import jakarta.annotation.PostConstruct;
import jakarta.mail.MessagingException;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.bluemoon.account.dto.BootstrapResponse;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.exception.AccountAlreadyInitializedException;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.common.exception.ApiError;
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.MailConfig;
import vn.bluemoon.config.TemplateEngine;
import vn.bluemoon.event.AccountCreatedEvent;

@Service
public class BootstrapService {

  private final AccountRepository accountRepository;
  private final ActivationTokenService activationTokenService;
  private final PasswordEncoder passwordEncoder;
  private final ApplicationEventPublisher eventPublisher;

  @Value("${app.initial-admin.email}")
  private String initialAdminEmail;

  @Value("${app.initial-admin.full-name}")
  private String initialAdminFullName;

  @Value("${app.initial-admin.plain-text-password:defaultPass123}")
  private String initialAdminPlainTextPassword;

  public BootstrapService(
      AccountRepository accountRepository,
      ActivationTokenService activationTokenService,
      PasswordEncoder passwordEncoder,
      ApplicationEventPublisher eventPublisher) {
    this.accountRepository = accountRepository;
    this.activationTokenService = activationTokenService;
    this.passwordEncoder = passwordEncoder;
    this.eventPublisher = eventPublisher;
  }

  /** Called after Spring context is fully initialized. */
  @PostConstruct
  @Transactional
  public void bootstrapIfNeeded() {
    // Empty-store guard: only bootstrap when no ACCOUNT_ADMIN exists
    if (accountRepository.countByRole("ACCOUNT_ADMIN") > 0) {
      throw new AccountAlreadyInitializedException();
    }

    String password = initialAdminPlainTextPassword;
    if (password == null || password.isBlank()) {
      password = generateTemporaryPassword();
    }

    String encodedPassword = passwordEncoder.encode(password);

    Account admin = new Account();
    admin.setEmail(initialAdminEmail);
    admin.setFullName(initialAdminFullName);
    admin.setPasswordHash(encodedPassword);
    admin.setRole("ACCOUNT_ADMIN");
    admin.setStatus("PENDING_ACTIVATION");
    admin.setActivatedAt(null);
    admin.setCreatedAt(Instant.now());
    admin.setUpdatedAt(Instant.now());

    accountRepository.save(admin);

    // Generate 24-hour activation token
    String token = activationTokenService.createToken(admin.getId(), ChronoUnit.HOURS.toMinutes(24));

    // Schedule email sending after transaction commit
    // This ensures the account is persisted before the email is sent
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            sendActivationEmail(admin, token);
          }
        });

    return new BootstrapResponse("Initial administrator created. Activation link sent to " + initialAdminEmail);
  }

  /** Operator recovery command: resend activation link for the initial administrator. */
  @Transactional
  public BootstrapResponse resendActivationLink() {
    if (accountRepository.countByRole("ACCOUNT_ADMIN") != 1) {
      throw new BootstrapService.BootstrapException(
          "Expected exactly one ACCOUNT_ADMIN, found "
              + accountRepository.countByRole("ACCOUNT_ADMIN"));
    }

    Account admin = accountRepository.findByRole("ACCOUNT_ADMIN")
        .orElseThrow(() -> new AccountAlreadyInitializedException("ACCOUNT_ADMIN"));

    if (admin.getStatus() != "PENDING_ACTIVATION") {
      throw new BootstrapService.BootstrapException("Account is not in PENDING_ACTIVATION state");
    }

    String token = activationTokenService.createToken(admin.getId(), ChronoUnit.HOURS.toMinutes(24));

    // Publish event to send activation email
    eventPublisher.publishEvent(
        new AccountCreatedEvent(admin.getId(), admin.getEmail(), token));

    return new BootstrapResponse("Activation link resent to " + admin.getEmail());
  }

  /** Generate a random temporary password if not configured. */
  private String generateTemporaryPassword() {
    String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 16; i++) {
      sb.append(chars.charAt((int) (Math.random() * chars.length())));
    }
    return sb.toString();
  }

  private void sendActivationEmail(Account admin, String token) {
    try {
      // Use MailService or template engine to send activation email
      // The actual email sending logic follows ADR-012: Gmail SMTP with app password
      // For now, publish event; MailService configuration handles actual delivery
      eventPublisher.publishEvent(
          new AccountCreatedEvent(admin.getId(), admin.getEmail(), token));
    } catch (Exception e) {
      // Log failure without exposing credentials
      // Account stays PENDING_ACTIVATION; operator can use resendActivationLink
    }
  }

  /** Bootstrap exception inner class for operator recovery. */
  public static class BootstrapException extends RuntimeException {
    public BootstrapException(String message) {
      super(message);
    }
  }
}