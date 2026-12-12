package vn.bluemoon.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.exception.AccountNotFoundException;
import vn.bluemoon.account.exception.BootstrapException;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.event.AccountCreatedEvent;

@ExtendWith(MockitoExtension.class)
class BootstrapServiceTest {

  @Mock private AccountRepository accountRepository;
  @Mock private AccountStatusEventRepository accountStatusEventRepository;
  @Mock private ActivationTokenService activationTokenService;
  @Mock private ApplicationEventPublisher eventPublisher;
  @Mock private TransactionTemplate transactionTemplate;
  @Mock private TransactionStatus transactionStatus;

  private BootstrapService bootstrapService;

  @BeforeEach
  void setUp() {
    bootstrapService = new BootstrapService(
        accountRepository,
        accountStatusEventRepository,
        activationTokenService,
        eventPublisher,
        transactionTemplate);

    lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
      TransactionCallback<?> callback = invocation.getArgument(0);
      return callback.doInTransaction(transactionStatus);
    });
  }

  @Test
  void skipsWhenBootstrapIsDisabled() {
    ReflectionTestUtils.setField(bootstrapService, "bootstrapEnabled", false);
    ReflectionTestUtils.setField(bootstrapService, "initialAdminEmail", "admin@bluemoon.vn");

    boolean created = bootstrapService.bootstrapIfNeeded();

    assertThat(created).isFalse();
    verify(accountRepository, never()).count();
    verify(accountRepository, never()).saveAndFlush(any());
    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void throwsWhenBootstrapIsEnabledWithoutEmail() {
    ReflectionTestUtils.setField(bootstrapService, "bootstrapEnabled", true);
    ReflectionTestUtils.setField(bootstrapService, "initialAdminEmail", "   ");

    assertThatThrownBy(() -> bootstrapService.bootstrapIfNeeded())
        .isInstanceOf(BootstrapException.class);
    verify(accountRepository, never()).saveAndFlush(any());
    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void skipsWhenAccountStoreIsNotEmpty() {
    ReflectionTestUtils.setField(bootstrapService, "bootstrapEnabled", true);
    ReflectionTestUtils.setField(bootstrapService, "initialAdminEmail", "admin@bluemoon.vn");
    when(accountRepository.count()).thenReturn(1L);

    boolean created = bootstrapService.bootstrapIfNeeded();

    assertThat(created).isFalse();
    verify(accountRepository, never()).saveAndFlush(any());
    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void createsPendingAdminAndPublishesPostCommitEventWhenStoreIsEmpty() {
    UUID adminId = UUID.randomUUID();
    ReflectionTestUtils.setField(bootstrapService, "bootstrapEnabled", true);
    ReflectionTestUtils.setField(bootstrapService, "initialAdminEmail", "  Admin@BlueMoon.VN ");
    ReflectionTestUtils.setField(bootstrapService, "initialAdminFullName", "  Initial Admin  ");

    when(accountRepository.count()).thenReturn(0L);
    when(accountRepository.existsByRole(Account.ROLE_ADMIN)).thenReturn(false);
    when(accountRepository.saveAndFlush(any(Account.class))).thenAnswer(invocation -> {
      Account account = invocation.getArgument(0);
      account.setId(adminId);
      return account;
    });
    when(activationTokenService.createToken(adminId, null)).thenReturn("raw-activation-token");

    boolean created = bootstrapService.bootstrapIfNeeded();

    assertThat(created).isTrue();

    ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
    verify(accountRepository).saveAndFlush(accountCaptor.capture());
    Account saved = accountCaptor.getValue();
    assertThat(saved.getEmail()).isEqualTo("admin@bluemoon.vn");
    assertThat(saved.getFullName()).isEqualTo("Initial Admin");
    assertThat(saved.getRole()).isEqualTo(Account.ROLE_ADMIN);
    assertThat(saved.getStatus()).isEqualTo(Account.STATUS_PENDING_ACTIVATION);
    assertThat(saved.getPasswordHash()).isNull();
    assertThat(saved.getActivatedAt()).isNull();
    assertThat(saved.getCreatedBy()).isNull();

    ArgumentCaptor<AccountStatusEvent> statusEventCaptor = ArgumentCaptor.forClass(AccountStatusEvent.class);
    verify(accountStatusEventRepository).save(statusEventCaptor.capture());
    AccountStatusEvent statusEvent = statusEventCaptor.getValue();
    assertThat(statusEvent.getAccountId()).isEqualTo(adminId);
    assertThat(statusEvent.getFromStatus()).isNull();
    assertThat(statusEvent.getToStatus()).isEqualTo(Account.STATUS_PENDING_ACTIVATION);
    assertThat(statusEvent.getChangedByAccountId()).isNull();

    ArgumentCaptor<AccountCreatedEvent> eventCaptor = ArgumentCaptor.forClass(AccountCreatedEvent.class);
    verify(eventPublisher).publishEvent(eventCaptor.capture());
    AccountCreatedEvent publishedEvent = eventCaptor.getValue();
    assertThat(publishedEvent.accountId()).isEqualTo(adminId);
    assertThat(publishedEvent.email()).isEqualTo("admin@bluemoon.vn");
    assertThat(publishedEvent.activationToken()).isEqualTo("raw-activation-token");
  }

  @Test
  void skipsGracefullyOnConcurrentStartupUniqueViolation() {
    ReflectionTestUtils.setField(bootstrapService, "bootstrapEnabled", true);
    ReflectionTestUtils.setField(bootstrapService, "initialAdminEmail", "admin@bluemoon.vn");

    when(accountRepository.count()).thenReturn(0L);
    when(accountRepository.existsByRole(Account.ROLE_ADMIN))
        .thenReturn(false)
        .thenReturn(true);
    when(accountRepository.saveAndFlush(any(Account.class)))
        .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

    boolean created = bootstrapService.bootstrapIfNeeded();

    assertThat(created).isFalse();
    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void recoversPendingAdminByRotatingTokenAndPublishingEvent() {
    UUID adminId = UUID.randomUUID();
    Account pendingAdmin = new Account();
    pendingAdmin.setId(adminId);
    pendingAdmin.setEmail("admin@bluemoon.vn");
    pendingAdmin.setRole(Account.ROLE_ADMIN);
    pendingAdmin.setStatus(Account.STATUS_PENDING_ACTIVATION);
    pendingAdmin.setActivatedAt(null);

    when(accountRepository.findByRole(Account.ROLE_ADMIN)).thenReturn(Optional.of(pendingAdmin));
    when(activationTokenService.createReplacementToken(adminId, null)).thenReturn("replacement-token");

    bootstrapService.recoverInitialAdmin();

    verify(activationTokenService).createReplacementToken(eq(adminId), eq(null));
    ArgumentCaptor<AccountCreatedEvent> eventCaptor = ArgumentCaptor.forClass(AccountCreatedEvent.class);
    verify(eventPublisher).publishEvent(eventCaptor.capture());
    assertThat(eventCaptor.getValue().accountId()).isEqualTo(adminId);
    assertThat(eventCaptor.getValue().email()).isEqualTo("admin@bluemoon.vn");
    assertThat(eventCaptor.getValue().activationToken()).isEqualTo("replacement-token");
  }

  @Test
  void refusesRecoveryWhenAdminIsAlreadyActive() {
    Account activeAdmin = new Account();
    activeAdmin.setId(UUID.randomUUID());
    activeAdmin.setEmail("admin@bluemoon.vn");
    activeAdmin.setRole(Account.ROLE_ADMIN);
    activeAdmin.setStatus(Account.STATUS_ACTIVE);
    activeAdmin.setActivatedAt(Instant.now());

    when(accountRepository.findByRole(Account.ROLE_ADMIN)).thenReturn(Optional.of(activeAdmin));

    assertThatThrownBy(() -> bootstrapService.recoverInitialAdmin())
        .isInstanceOf(IllegalStateException.class);
    verify(activationTokenService, never()).createReplacementToken(any(), any());
    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void refusesRecoveryWhenNoAdminExists() {
    when(accountRepository.findByRole(Account.ROLE_ADMIN)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> bootstrapService.recoverInitialAdmin())
        .isInstanceOf(AccountNotFoundException.class);
    verify(eventPublisher, never()).publishEvent(any());
  }
}
