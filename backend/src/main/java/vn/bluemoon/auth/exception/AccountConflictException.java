package vn.bluemoon.auth.exception;

public class AccountConflictException extends RuntimeException {
  public AccountConflictException(String message) {
    super(message);
  }
}
