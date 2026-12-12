package vn.bluemoon.account.service;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;

@ExtendWith(MockitoExtension.class)
class InitialAdminRecoveryCommandTest {

  @Mock private BootstrapService bootstrapService;
  @Mock private ApplicationArguments arguments;

  private InitialAdminRecoveryCommand command;

  @BeforeEach
  void setUp() {
    command = new InitialAdminRecoveryCommand(bootstrapService);
  }

  @Test
  void doesNothingWhenTheOperatorDoesNotPassTheRecoveryOption() {
    when(arguments.containsOption(InitialAdminRecoveryCommand.OPTION)).thenReturn(false);

    command.run(arguments);

    verify(bootstrapService, never()).recoverInitialAdmin();
  }

  @Test
  void rotatesThePendingTokenWhenTheOperatorPassesTheRecoveryOption() {
    when(arguments.containsOption(InitialAdminRecoveryCommand.OPTION)).thenReturn(true);
    when(bootstrapService.recoverInitialAdmin()).thenReturn(true);

    command.run(arguments);

    verify(bootstrapService).recoverInitialAdmin();
  }
}
