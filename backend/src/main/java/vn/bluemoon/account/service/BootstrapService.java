package vn.bluemoon.account.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.exception.AccountNotFoundException;
import vn.bluemoon.account.exception.BootstrapException;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.event.AccountCreatedEvent;

@Service
public class BootstrapService {

  private static final Logger log = LoggerFactory.getLogger(BootstrapService.class);

  private final AccountRepository accountRepository;
  private final AccountStatusEventRepository accountStatusEventRepository;
  private final ActivationTokenService activationTokenService;
  private final ApplicationEventPublisher eventPublisher;
  private final TransactionTemplate transactionTemplate;

  @Value("${app.initial-admin.enabled:false}")
  private boolean bootstrapEnabled;

  @Value("${app.initial-admin.email:}")
  private String initialAdminEmail;

  @Value("${app.initial-admin.full-name:System Administrator}")
  private String initialAdminFullName;

  @Value("${app.initial-admin.recover:false}")
  private boolean recoverEnabled;

  public BootstrapService(
      AccountRepository accountRepository,
      AccountStatusEventRepository accountStatusEventRepository,
      ActivationTokenService activationTokenService,
      ApplicationEventPublisher eventPublisher,
      TransactionTemplate transactionTemplate) {
    this.accountRepository = accountRepository;
    this.accountStatusEventRepository = accountStatusEventRepository;
    this.activationTokenService = activationTokenService;
    this.eventPublisher = eventPublisher;
    this.transactionTemplate = transactionTemplate;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onApplicationReady() {
    if (recoverEnabled) {
      log.info("Operator recovery enabled: rotating initial administrator activation token");
      recoverInitialAdmin();
      return;
    }

    if (bootstrapEnabled) {
      bootstrapIfNeeded();
    }
  }

  public boolean bootstrapIfNeeded() {
    if (!bootstrapEnabled) {
      log.debug("Initial admin bootstrap skipped: disabled by configuration");
      return false;
    }

    String normalizedEmail = Account.normalizeEmail(initialAdminEmail);
    if (normalizedEmail == null) {
      log.error("Initial admin bootstrap failed: app.initial-admin.email is missing or blank");
      throw new BootstrapException("app.initial-admin.email must be configured when bootstrap is enabled");
    }

    record BootstrapResult(UUID adminId, String email, String rawToken) {}

    BootstrapResult result;
    try {
      result = transactionTemplate.execute(status -> {
        if (accountRepository.count() > 0 || accountRepository.existsByRole(Account.ROLE_ADMIN)) {
          log.info("Initial admin bootstrap skipped: account store is not empty");
          return null;
        }

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        String resolvedFullName = (initialAdminFullName == null || initialAdminFullName.isBlank())
            ? "System Administrator"
            : initialAdminFullName.trim();

        Account admin = new Account();
        admin.setEmail(normalizedEmail);
        admin.setFullName(resolvedFullName);
        admin.setPhone(null);
        admin.setPasswordHash(null);
        admin.setRole(Account.ROLE_ADMIN);
        admin.setStatus(Account.STATUS_PENDING_ACTIVATION);
        admin.setActivatedAt(null);
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        admin.setCreatedBy(null);
        admin.setUpdatedBy(null);

        Account savedAdmin = accountRepository.saveAndFlush(admin);

        AccountStatusEvent statusEvent = new AccountStatusEvent();
        statusEvent.setAccountId(savedAdmin.getId());
        statusEvent.setFromStatus(null);
        statusEvent.setToStatus(Account.STATUS_PENDING_ACTIVATION);
        statusEvent.setReason("Initial administrator bootstrap");
        statusEvent.setChangedAt(now);
        statusEvent.setChangedByAccountId(null);
        accountStatusEventRepository.save(statusEvent);

        String rawToken = activationTokenService.createToken(savedAdmin.getId(), null);

        log.info("Initial admin bootstrap created pending administrator for email={}", savedAdmin.getEmail());
        return new BootstrapResult(savedAdmin.getId(), savedAdmin.getEmail(), rawToken);
      });
    } catch (DataIntegrityViolationException ex) {
      if (accountRepository.existsByRole(Account.ROLE_ADMIN)) {
        log.info("Initial admin bootstrap skipped: concurrent startup already initialized administrator");
        return false;
      }
      log.error("Initial admin bootstrap failed due to database constraint violation for email={}", normalizedEmail);
      throw new BootstrapException("Failed to bootstrap initial administrator", ex);
    }

    if (result != null) {
      eventPublisher.publishEvent(
          new AccountCreatedEvent(result.adminId(), result.email(), result.rawToken()));
      return true;
    }

    return false;
  }

  public void recoverInitialAdmin() {
    record RecoveryResult(UUID adminId, String email, String rawToken) {}

    RecoveryResult result = transactionTemplate.execute(status -> {
      Account admin = accountRepository.findByRole(Account.ROLE_ADMIN)
          .orElseThrow(() -> new AccountNotFoundException("No initial administrator account exists to recover"));

      if (!Account.STATUS_PENDING_ACTIVATION.equals(admin.getStatus()) || admin.getActivatedAt() != null) {
        log.warn("Operator recovery refused: administrator email={} is already activated or not pending", admin.getEmail());
        throw new IllegalStateException("Recovery is permitted only while no activated account administrator exists");
      }

      String rawToken = activationTokenService.createReplacementToken(admin.getId(), null);
      log.info("Operator recovery rotated pending activation token for email={}", admin.getEmail());
      return new RecoveryResult(admin.getId(), admin.getEmail(), rawToken);
    });

    if (result != null) {
      eventPublisher.publishEvent(
          new AccountCreatedEvent(result.adminId(), result.email(), result.rawToken()));
    }
  }
}
