package vn.bluemoon.fee.common;

import org.springframework.http.HttpStatus;

public class FeeException extends RuntimeException {
  private final HttpStatus status;
  private final String code;
  private final String field;

  private FeeException(HttpStatus status, String code, String message, String field) {
    super(message);
    this.status = status;
    this.code = code;
    this.field = field;
  }

  public static FeeException validation(String field, String message) {
    return new FeeException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED", message, field);
  }

  public static FeeException notFound(String message) {
    return new FeeException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message, null);
  }

  public static FeeException conflict(String code, String message) {
    return new FeeException(HttpStatus.CONFLICT, code, message, null);
  }

  public HttpStatus status() {
    return status;
  }

  public String code() {
    return code;
  }

  public String field() {
    return field;
  }
}
