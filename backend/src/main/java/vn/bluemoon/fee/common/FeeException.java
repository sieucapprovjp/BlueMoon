package vn.bluemoon.fee.common;

import java.util.List;
import org.springframework.http.HttpStatus;
import vn.bluemoon.common.exception.ApiError;

public class FeeException extends RuntimeException {
  private final HttpStatus status;
  private final String code;
  private final String field;
  private final List<ApiError.Detail> details;

  private FeeException(HttpStatus status, String code, String message, String field,
      List<ApiError.Detail> details) {
    super(message);
    this.status = status;
    this.code = code;
    this.field = field;
    this.details = details;
  }

  public static FeeException validation(String field, String message) {
    return new FeeException(
        HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED", message, field, List.of());
  }

  /** A 422 with its own machine-readable code, for rules the client can act on individually. */
  public static FeeException unprocessable(String code, String field, String message) {
    return new FeeException(HttpStatus.UNPROCESSABLE_ENTITY, code, message, field, List.of());
  }

  public static FeeException unauthenticated() {
    return new FeeException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
        "Authentication is required.", null, List.of());
  }

  public static FeeException notFound(String message) {
    return new FeeException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message, null, List.of());
  }

  public static FeeException conflict(String code, String message) {
    return new FeeException(HttpStatus.CONFLICT, code, message, null, List.of());
  }

  public static FeeException conflict(String code, String field, String message) {
    return new FeeException(HttpStatus.CONFLICT, code, message, field, List.of());
  }

  public static FeeException conflict(String code, String message, List<ApiError.Detail> details) {
    return new FeeException(HttpStatus.CONFLICT, code, message, null, List.copyOf(details));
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

  public List<ApiError.Detail> details() {
    return details;
  }
}
