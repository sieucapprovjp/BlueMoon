package vn.bluemoon.account.exception;

public class BootstrapException extends RuntimeException {
  public BootstrapException(String message) {
    super(message);
  }

  public BootstrapException(String message, Throwable cause) {
    super(message, cause);
  }
}
