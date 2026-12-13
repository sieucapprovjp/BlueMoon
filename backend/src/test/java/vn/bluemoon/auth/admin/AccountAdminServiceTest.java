package vn.bluemoon.auth.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.auth.AuthException;
import vn.bluemoon.auth.RefreshSessionRepository;

class AccountAdminServiceTest {
  private final AccountRepository accounts = mock(AccountRepository.class);
  private final AccountStatusEventRepository events = mock(AccountStatusEventRepository.class);
  private final ActivationTokenService tokens = mock(ActivationTokenService.class);
  private final RefreshSessionRepository sessions = mock(RefreshSessionRepository.class);
  private final AccountAdminService service = new AccountAdminService(accounts, events, tokens, sessions);
  private final UUID actor = UUID.randomUUID();
  private final UUID id = UUID.randomUUID();
  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account();
    account.setId(id);
    account.setRole(Account.ROLE_STAFF);
    account.setStatus(Account.STATUS_ACTIVE);
    when(accounts.lockById(id)).thenReturn(Optional.of(account));
    when(accounts.saveAndFlush(any(Account.class))).thenAnswer(call -> {
      Account saved = call.getArgument(0);
      if (saved.getId() == null) saved.setId(UUID.randomUUID());
      return saved;
    });
  }

  private static void assertStatus(Throwable thrown, HttpStatus expected) {
    assertThat(thrown).isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(expected));
  }

  @Test
  void issuesAPendingStaffAccountWithAnAuditedEventAndALink() {
    when(accounts.existsByEmail("new@example.com")).thenReturn(false);
    when(tokens.createToken(any(UUID.class), eq(actor))).thenReturn("raw-token");

    var issued = service.issueStaff("  New@Example.com ", "New Staff", " ", actor);

    Account saved = issued.account();
    assertThat(saved.getEmail()).isEqualTo("new@example.com");
    assertThat(saved.getRole()).isEqualTo(Account.ROLE_STAFF);
    assertThat(saved.getStatus()).isEqualTo(Account.STATUS_PENDING_ACTIVATION);
    assertThat(saved.getPhone()).isNull();
    assertThat(saved.getCreatedBy()).isEqualTo(actor);
    assertThat(issued.rawToken()).isEqualTo("raw-token");
    ArgumentCaptor<AccountStatusEvent> event = ArgumentCaptor.forClass(AccountStatusEvent.class);
    verify(events).save(event.capture());
    assertThat(event.getValue().getToStatus()).isEqualTo(Account.STATUS_PENDING_ACTIVATION);
    assertThat(event.getValue().getChangedByAccountId()).isEqualTo(actor);
  }

  @Test
  void aDuplicateEmailIs409() {
    when(accounts.existsByEmail("dup@example.com")).thenReturn(true);

    assertThatThrownBy(() -> service.issueStaff("dup@example.com", "Dup", null, actor))
        .satisfies(e -> assertStatus(e, HttpStatus.CONFLICT));
    verify(accounts, never()).saveAndFlush(any());
  }

  @Test
  void aReplacementLinkIsOnlyForAPendingAccount() {
    assertThatThrownBy(() -> service.issueReplacementLink(id, actor))
        .satisfies(e -> assertStatus(e, HttpStatus.CONFLICT));

    account.setStatus(Account.STATUS_PENDING_ACTIVATION);
    when(tokens.createReplacementToken(id, actor)).thenReturn("replacement");
    assertThat(service.issueReplacementLink(id, actor).rawToken()).isEqualTo("replacement");
  }

  @Test
  void anUnknownAccountIs404() {
    assertThatThrownBy(() -> service.disable(UUID.randomUUID(), "why", actor))
        .satisfies(e -> assertStatus(e, HttpStatus.NOT_FOUND));
  }

  @Test
  void disablingRecordsTheReasonAndRevokesEverySession() {
    service.disable(id, " Left the board ", actor);

    assertThat(account.getStatus()).isEqualTo(Account.STATUS_DISABLED);
    ArgumentCaptor<AccountStatusEvent> event = ArgumentCaptor.forClass(AccountStatusEvent.class);
    verify(events).save(event.capture());
    assertThat(event.getValue().getReason()).isEqualTo("Left the board");
    assertThat(event.getValue().getFromStatus()).isEqualTo(Account.STATUS_ACTIVE);
    verify(sessions).revokeAllForAccount(eq(id), any(Instant.class), eq("ACCOUNT_DISABLED"));
  }

  @Test
  void theAdministratorAndNonActiveAccountsCannotBeDisabled() {
    account.setRole(Account.ROLE_ADMIN);
    assertThatThrownBy(() -> service.disable(id, "x", actor)).satisfies(e -> assertStatus(e, HttpStatus.CONFLICT));

    account.setRole(Account.ROLE_STAFF);
    account.setStatus(Account.STATUS_PENDING_ACTIVATION);
    assertThatThrownBy(() -> service.disable(id, "x", actor)).satisfies(e -> assertStatus(e, HttpStatus.CONFLICT));
    verify(sessions, never()).revokeAllForAccount(any(), any(), any());
  }

  @Test
  void restoringNeedsADisabledAccount() {
    assertThatThrownBy(() -> service.restore(id, "back", actor)).satisfies(e -> assertStatus(e, HttpStatus.CONFLICT));

    account.setStatus(Account.STATUS_DISABLED);
    service.restore(id, "back", actor);
    assertThat(account.getStatus()).isEqualTo(Account.STATUS_ACTIVE);
  }

  @Test
  void listRejectsAnOutOfRangePage() {
    assertThatThrownBy(() -> service.list(-1, 20)).satisfies(e -> assertStatus(e, HttpStatus.UNPROCESSABLE_ENTITY));
    assertThatThrownBy(() -> service.list(0, 101)).satisfies(e -> assertStatus(e, HttpStatus.UNPROCESSABLE_ENTITY));
  }
}
