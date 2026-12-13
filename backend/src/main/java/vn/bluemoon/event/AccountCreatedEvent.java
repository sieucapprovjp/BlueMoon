package vn.bluemoon.event;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

public final class AccountCreatedEvent {
  private final UUID accountId;
  private final String email;
  private final String activationToken;
  private final AtomicReference<Boolean> sent = new AtomicReference<>();

  public AccountCreatedEvent(UUID accountId, String email, String activationToken) {
    this.accountId = accountId;
    this.email = email;
    this.activationToken = activationToken;
  }

  public UUID accountId() { return accountId; }
  public String email() { return email; }
  public String activationToken() { return activationToken; }
  public void setSent(boolean value) { sent.set(value); }
  public boolean sent() { return Boolean.TRUE.equals(sent.get()); }
}
