package vn.bluemoon.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.entity.ActivationToken;
import vn.bluemoon.activation.repository.ActivationTokenRepository;
import vn.bluemoon.activation.service.ActivationTokenService;

class AccountActivationServiceTest {
  private final AccountRepository accounts = mock(AccountRepository.class);
  private final ActivationTokenRepository tokens = mock(ActivationTokenRepository.class);
  private final AccountStatusEventRepository events = mock(AccountStatusEventRepository.class);
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
  private final AccountActivationService service = new AccountActivationService(accounts, tokens, events, encoder);
  private final UUID id = UUID.randomUUID();
  private Account account;
  private ActivationToken token;

  @BeforeEach
  void setUp() {
    account = new Account();
    account.setId(id);
    account.setStatus(Account.STATUS_PENDING_ACTIVATION);
    token = new ActivationToken();
    token.setExpiresAt(Instant.now().plusSeconds(3600));
    when(accounts.lockById(id)).thenReturn(Optional.of(account));
    when(tokens.lockByTokenHashAndAccountId(ActivationTokenService.hashToken("raw"), id))
        .thenReturn(Optional.of(token));
  }

  @Test
  void activatesWithAHashedPasswordAndRecordsAStatusEvent() {
    Account result = service.activate(id, "raw", "Passw0rdOK");
    assertThat(result.getStatus()).isEqualTo(Account.STATUS_ACTIVE);
    assertThat(encoder.matches("Passw0rdOK", result.getPasswordHash())).isTrue();
    assertThat(token.getUsedAt()).isNotNull();
    verify(events).save(any(AccountStatusEvent.class));
  }

  @Test
  void rejectsAnInvalidUsedOrExpiredLinkWith401() {
    token.setExpiresAt(Instant.now().minusSeconds(1));
    assertThatThrownBy(() -> service.activate(id, "raw", "Passw0rdOK"))
        .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
    assertThatThrownBy(() -> service.activate(id, "other", "Passw0rdOK"))
        .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
  }

  @Test
  void rejectsWeakPasswordsWithoutConsumingTheLink() {
    assertThatThrownBy(() -> service.activate(id, "raw", "weak"))
        .isInstanceOfSatisfying(AuthException.class,
            e -> assertThat(e.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    assertThat(token.getUsedAt()).isNull();
  }

  @Test
  void rejectsActivatedAndMissingAccounts() {
    account.setStatus(Account.STATUS_ACTIVE);
    assertThatThrownBy(() -> service.activate(id, "raw", "Passw0rdOK"))
        .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT));
    UUID missing = UUID.randomUUID();
    when(accounts.lockById(missing)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.activate(missing, "raw", "Passw0rdOK"))
        .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.NOT_FOUND));
  }
}
