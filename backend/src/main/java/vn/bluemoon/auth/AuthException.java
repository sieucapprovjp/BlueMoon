package vn.bluemoon.auth;

import org.springframework.http.HttpStatus;

/** Auth-lane failure mapped by {@link AuthExceptionHandler}; messages never contain credentials. */
public class AuthException extends RuntimeException {
  private final HttpStatus status;
  private final String code;

  public AuthException(HttpStatus status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }

  public HttpStatus status() { return status; }
  public String code() { return code; }
}
