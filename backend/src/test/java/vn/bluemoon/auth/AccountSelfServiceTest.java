package vn.bluemoon.auth;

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
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;

class AccountSelfServiceTest {
  private final AccountRepository accounts = mock(AccountRepository.class);
  private final RefreshSessionRepository sessions = mock(RefreshSessionRepository.class);
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
  private final AccountSelfService service = new AccountSelfService(accounts, sessions, encoder);
  private final UUID id = UUID.randomUUID();
  private final UUID family = UUID.randomUUID();
  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account();
    account.setId(id);
    account.setStatus(Account.STATUS_ACTIVE);
    account.setPasswordHash(encoder.encode("OldPassw0rd"));
    when(accounts.lockById(id)).thenReturn(Optional.of(account));
    when(accounts.saveAndFlush(any(Account.class))).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  void updatesOnlyNameAndPhoneAndClearsABlankPhone() {
    account.setPhone("0123");
    Account result = service.updateProfile(id, "  New Name ", "  ");

    assertThat(result.getFullName()).isEqualTo("New Name");
    assertThat(result.getPhone()).isNull();
    assertThat(result.getUpdatedBy()).isEqualTo(id);
  }

  @Test
  void changingThePasswordKeepsOnlyTheCurrentSession() {
    Account result = service.changePassword(id, family, "OldPassw0rd", "NewPassw0rd");

    assertThat(encoder.matches("NewPassw0rd", result.getPasswordHash())).isTrue();
    verify(sessions).revokeOtherFamilies(eq(id), eq(family), any(Instant.class), eq("PASSWORD_CHANGED"));
  }

  @Test
  void aWrongCurrentPasswordIs422NotAnExpiredSession() {
    assertThatThrownBy(() -> service.changePassword(id, family, "nope", "NewPassw0rd"))
        .isInstanceOfSatisfying(AuthException.class,
            e -> assertThat(e.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    verify(sessions, never()).revokeOtherFamilies(any(), any(), any(), any());
  }

  @Test
  void aWeakNewPasswordIs422() {
    assertThatThrownBy(() -> service.changePassword(id, family, "OldPassw0rd", "weak"))
        .isInstanceOfSatisfying(AuthException.class,
            e -> assertThat(e.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    assertThat(encoder.matches("OldPassw0rd", account.getPasswordHash())).isTrue();
  }

  @Test
  void aDisabledAccountCannotUseSelfService() {
    account.setStatus(Account.STATUS_DISABLED);

    assertThatThrownBy(() -> service.updateProfile(id, "N", null))
        .isInstanceOfSatisfying(AuthException.class,
            e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
  }
}
