package vn.bluemoon.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.auth.service.RefreshSessionService;
import vn.bluemoon.event.AccountCreatedEvent;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
  @Mock AccountRepository accountRepository;
  @Mock AccountStatusEventRepository statusEventRepository;
  @Mock ActivationTokenService activationTokenService;
  @Mock RefreshSessionService refreshSessionService;
  @Mock ApplicationEventPublisher eventPublisher;

  @AfterEach
  void clearTransactionSynchronization() {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.clearSynchronization();
    }
  }

  @Test
  void staffIssueNormalizesEmailAndReportsPostCommitMailOutcome() {
    UUID actorId = UUID.randomUUID();
    UUID newAccountId = UUID.randomUUID();
    when(accountRepository.existsByEmailIgnoreCase("staff@example.com")).thenReturn(false);
    when(activationTokenService.createToken(newAccountId, actorId)).thenReturn("raw-token-only-in-memory");
    when(accountRepository.saveAndFlush(any(Account.class))).thenAnswer(invocation -> {
      Account account = invocation.getArgument(0);
      account.setId(newAccountId);
      return account;
    });
    doAnswer(invocation -> {
      ((AccountCreatedEvent) invocation.getArgument(0)).setSent(true);
      return null;
    }).when(eventPublisher).publishEvent(any(AccountCreatedEvent.class));

    TransactionSynchronizationManager.initSynchronization();
    AccountService.IssueResult result = new AccountService(accountRepository, statusEventRepository,
        activationTokenService, refreshSessionService, eventPublisher)
        .issueStaffAccount(" Staff@Example.com ", "Staff Person", null, actorId);

    assertThat(result.account().getEmail()).isEqualTo("staff@example.com");
    assertThat(result.account().getStatus()).isEqualTo(Account.STATUS_PENDING_ACTIVATION);
    for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
      synchronization.afterCommit();
    }
    assertThat(result.activationEmailSent()).isTrue();
    verify(eventPublisher).publishEvent(any(AccountCreatedEvent.class));
  }

  @Test
  void disablingStaffRecordsActorReasonAndRevokesSessions() {
    UUID actorId = UUID.randomUUID();
    UUID staffId = UUID.randomUUID();
    Account staff = account(staffId, Account.STATUS_ACTIVE);
    when(accountRepository.findLockedById(staffId)).thenReturn(java.util.Optional.of(staff));
    when(accountRepository.save(staff)).thenReturn(staff);

    Account disabled = new AccountService(accountRepository, statusEventRepository,
        activationTokenService, refreshSessionService, eventPublisher)
        .disableStaffAccount(staffId, "Left the board", actorId);

    assertThat(disabled.getStatus()).isEqualTo(Account.STATUS_DISABLED);
    ArgumentCaptor<AccountStatusEvent> event = ArgumentCaptor.forClass(AccountStatusEvent.class);
    verify(statusEventRepository).save(event.capture());
    assertThat(event.getValue().getChangedByAccountId()).isEqualTo(actorId);
    assertThat(event.getValue().getReason()).isEqualTo("Left the board");
    assertThat(event.getValue().getChangedAt()).isNotNull();
    verify(refreshSessionService).revokeAllForAccount(staffId, RefreshSessionService.REASON_ACCOUNT_DISABLED);
  }

  @Test
  void restoringStaffRecordsActorReasonWithoutRestoringOldSessions() {
    UUID actorId = UUID.randomUUID();
    UUID staffId = UUID.randomUUID();
    Account staff = account(staffId, Account.STATUS_DISABLED);
    when(accountRepository.findLockedById(staffId)).thenReturn(java.util.Optional.of(staff));
    when(accountRepository.save(staff)).thenReturn(staff);

    Account restored = new AccountService(accountRepository, statusEventRepository,
        activationTokenService, refreshSessionService, eventPublisher)
        .restoreStaffAccount(staffId, "Access approved", actorId);

    assertThat(restored.getStatus()).isEqualTo(Account.STATUS_ACTIVE);
    ArgumentCaptor<AccountStatusEvent> event = ArgumentCaptor.forClass(AccountStatusEvent.class);
    verify(statusEventRepository).save(event.capture());
    assertThat(event.getValue().getChangedByAccountId()).isEqualTo(actorId);
    assertThat(event.getValue().getReason()).isEqualTo("Access approved");
    verify(refreshSessionService, org.mockito.Mockito.never()).revokeAllForAccount(any(), any());
  }

  private static Account account(UUID id, String status) {
    Account account = new Account();
    account.setId(id);
    account.setEmail("staff@example.com");
    account.setFullName("Staff Person");
    account.setRole(Account.ROLE_STAFF);
    account.setStatus(status);
    account.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
    account.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
    return account;
  }
}
