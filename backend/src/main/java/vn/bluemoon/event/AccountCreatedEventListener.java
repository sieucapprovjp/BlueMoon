package vn.bluemoon.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.bluemoon.activation.service.ActivationEmailAdapter;

@Component
public class AccountCreatedEventListener {

  private final ActivationEmailAdapter activationEmailAdapter;

  public AccountCreatedEventListener(ActivationEmailAdapter activationEmailAdapter) {
    this.activationEmailAdapter = activationEmailAdapter;
  }

  @EventListener
  public void onAccountCreated(AccountCreatedEvent event) {
    activationEmailAdapter.sendActivationEmail(
        event.accountId(), event.email(), event.activationToken());
  }
}
