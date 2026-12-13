package vn.bluemoon.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.bluemoon.activation.service.ActivationEmailAdapter;

@Component
public class AccountCreatedEventListener {

  private static final Logger log = LoggerFactory.getLogger(AccountCreatedEventListener.class);

  private final ActivationEmailAdapter activationEmailAdapter;

  public AccountCreatedEventListener(ActivationEmailAdapter activationEmailAdapter) {
    this.activationEmailAdapter = activationEmailAdapter;
  }

  @EventListener
  public void onAccountCreated(AccountCreatedEvent event) {
    boolean sent = activationEmailAdapter.sendActivationEmail(
        event.accountId(), event.email(), event.activationToken());
    event.setSent(sent);
    if (sent) {
      log.info("Activation email sent to email={} for accountId={}", event.email(), event.accountId());
    } else {
      log.warn("Activation email failed for email={} for accountId={}; the account remains pending activation",
          event.email(), event.accountId());
    }
  }
}
