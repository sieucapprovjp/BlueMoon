package vn.bluemoon.temporaryrecord.service;

import org.springframework.http.HttpStatus;

public class TemporaryRecordException extends RuntimeException {
  private final HttpStatus status;
  private final String code;
  private final String field;

  public TemporaryRecordException(HttpStatus status, String code, String message, String field) {
    super(message);
    this.status = status;
    this.code = code;
    this.field = field;
  }

  public static TemporaryRecordException invalid(String field, String message) {
    return new TemporaryRecordException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED", message, field);
  }

  public static TemporaryRecordException notFound() {
    return new TemporaryRecordException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND",
        "The record or a required reference does not exist.", null);
  }

  public static TemporaryRecordException stateConflict() {
    return new TemporaryRecordException(HttpStatus.CONFLICT, "TEMPORARY_RECORD_STATE_CONFLICT",
        "Only a registered record can be edited, ended or cancelled.", null);
  }

  public HttpStatus status() { return status; }
  public String code() { return code; }
  public String field() { return field; }
}
