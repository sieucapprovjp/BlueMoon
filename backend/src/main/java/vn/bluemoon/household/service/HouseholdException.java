package vn.bluemoon.household.service;

import org.springframework.http.HttpStatus;

/** C3 domain failure; codes follow the C2 contract and messages never include database text. */
public class HouseholdException extends RuntimeException {
  private final HttpStatus status;
  private final String code;
  private final String field;

  public HouseholdException(HttpStatus status, String code, String message, String field) {
    super(message);
    this.status = status;
    this.code = code;
    this.field = field;
  }

  public static HouseholdException invalid(String field, String message) {
    return new HouseholdException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED", message, field);
  }

  public static HouseholdException notFound(String message) {
    return new HouseholdException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message, null);
  }

  public static HouseholdException conflict(String code, String message) {
    return new HouseholdException(HttpStatus.CONFLICT, code, message, null);
  }

  public HttpStatus status() { return status; }
  public String code() { return code; }
  public String field() { return field; }
}
