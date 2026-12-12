package vn.bluemoon.account.exception;

public class AccountNotFoundException extends RuntimeException {
  public AccountNotFoundException() {
    super("ACCOUNT_ADMIN not found");
  }

  public AccountNotFoundException(String message) {
    super(message);
  }
}
