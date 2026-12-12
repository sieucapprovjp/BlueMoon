package vn.bluemoon.account.exception;

public class AccountAlreadyInitializedException extends RuntimeException {
  public AccountAlreadyInitializedException() {
    super("Initial administrator account already exists");
  }
}