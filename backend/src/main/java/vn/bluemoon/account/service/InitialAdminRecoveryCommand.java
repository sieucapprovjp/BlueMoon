package vn.bluemoon.account.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class InitialAdminRecoveryCommand implements ApplicationRunner {

  public static final String OPTION = "recover-initial-admin";

  private static final Logger log = LoggerFactory.getLogger(InitialAdminRecoveryCommand.class);

  private final BootstrapService bootstrapService;

  public InitialAdminRecoveryCommand(BootstrapService bootstrapService) {
    this.bootstrapService = bootstrapService;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!args.containsOption(OPTION)) {
      return;
    }

    log.info("Operator requested initial administrator recovery");
    if (bootstrapService.recoverInitialAdmin()) {
      log.info("Initial administrator recovery rotated the pending activation token");
    } else {
      log.warn("Initial administrator recovery did not rotate a token: no pending administrator to recover");
    }
  }
}
