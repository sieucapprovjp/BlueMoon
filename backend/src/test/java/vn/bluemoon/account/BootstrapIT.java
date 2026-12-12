package vn.bluemoon.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.util.ReflectionTestUtils;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.account.service.BootstrapService;
import vn.bluemoon.activation.entity.ActivationToken;
import vn.bluemoon.activation.repository.ActivationTokenRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.event.AccountCreatedEvent;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@RecordApplicationEvents
class BootstrapIT {

  @Autowired private BootstrapService bootstrapService;
  @Autowired private AccountRepository accountRepository;
  @Autowired private AccountStatusEventRepository accountStatusEventRepository;
  @Autowired private ActivationTokenRepository activationTokenRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private ApplicationEvents applicationEvents;

  private final List<UUID> createdAccountIds = new ArrayList<>();

  @AfterEach
  void cleanUp() {
    ReflectionTestUtils.setField(bootstrapService, "bootstrapEnabled", false);
    ReflectionTestUtils.setField(bootstrapService, "initialAdminEmail", "");
    for (UUID accountId : createdAccountIds) {
      jdbc.update("UPDATE account_activation_token SET replacement_of_id = NULL WHERE account_id = ?", accountId);
      jdbc.update("DELETE FROM account_activation_token WHERE account_id = ?", accountId);
      jdbc.update("DELETE FROM account_status_event WHERE account_id = ?", accountId);
      jdbc.update("DELETE FROM account WHERE id = ?", accountId);
    }
    createdAccountIds.clear();
  }

  @Test
  void bootstrapsPendingAdminAndRotatesTokenAgainstPostgres18() {
    assertThat(passwordEncoder).isNotNull();

    // The full empty-store bootstrap flow requires a test database without accounts.
    assumeTrue(accountRepository.count() == 0,
        "Bootstrap integration test requires an empty account store");

    ReflectionTestUtils.setField(bootstrapService, "bootstrapEnabled", true);
    ReflectionTestUtils.setField(bootstrapService, "initialAdminEmail", "  Admin.Bootstrap@BlueMoon.VN ");
    ReflectionTestUtils.setField(bootstrapService, "initialAdminFullName", "Initial Administrator");

    boolean created = bootstrapService.bootstrapIfNeeded();
    assertThat(created).isTrue();

    Account admin = accountRepository.findByRole(Account.ROLE_ADMIN).orElseThrow();
    createdAccountIds.add(admin.getId());

    assertThat(admin.getEmail()).isEqualTo("admin.bootstrap@bluemoon.vn");
    assertThat(admin.getStatus()).isEqualTo(Account.STATUS_PENDING_ACTIVATION);
    assertThat(admin.getPasswordHash()).isNull();
    assertThat(admin.getActivatedAt()).isNull();
    assertThat(accountStatusEventRepository.findByAccountIdOrderByChangedAtDesc(admin.getId())).hasSize(1);

    ActivationToken firstToken = activationTokenRepository.findUnresolvedByAccountId(admin.getId()).orElseThrow();
    assertThat(firstToken.getTokenHash()).hasSize(32);

    // Second bootstrap run must be a no-op
    assertThat(bootstrapService.bootstrapIfNeeded()).isFalse();

    // Operator recovery rotates pending token and links replacement_of_id
    bootstrapService.recoverInitialAdmin();
    ActivationToken oldTokenReloaded = activationTokenRepository.findById(firstToken.getId()).orElseThrow();
    ActivationToken replacementToken = activationTokenRepository.findUnresolvedByAccountId(admin.getId()).orElseThrow();

    assertThat(oldTokenReloaded.getInvalidatedAt()).isNotNull();
    assertThat(replacementToken.getId()).isNotEqualTo(firstToken.getId());
    assertThat(replacementToken.getReplacementOfId()).isEqualTo(firstToken.getId());

    List<AccountCreatedEvent> events = applicationEvents.stream(AccountCreatedEvent.class).toList();
    assertThat(events).hasSize(2);
    assertThat(events.get(0).activationToken()).isNotEqualTo(events.get(1).activationToken());
    assertThat(ActivationTokenService.hashToken(events.get(1).activationToken()))
        .isEqualTo(replacementToken.getTokenHash());

    // Once activated, recovery must be a no-op instead of failing startup
    jdbc.update(
        "UPDATE account SET status = 'ACTIVE', password_hash = 'encoded-hash', activated_at = CURRENT_TIMESTAMP WHERE id = ?",
        admin.getId());
    assertThat(bootstrapService.recoverInitialAdmin()).isFalse();
    ActivationToken stillUnresolved =
        activationTokenRepository.findUnresolvedByAccountId(admin.getId()).orElseThrow();
    assertThat(stillUnresolved.getId()).isEqualTo(replacementToken.getId());
    assertThat(applicationEvents.stream(AccountCreatedEvent.class).count()).isEqualTo(2);
  }
}
