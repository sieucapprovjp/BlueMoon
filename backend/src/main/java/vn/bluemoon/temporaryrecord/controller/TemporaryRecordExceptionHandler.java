package vn.bluemoon.temporaryrecord.controller;

import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.bluemoon.common.exception.ApiError;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordException;

@RestControllerAdvice(basePackageClasses = TemporaryRecordExceptionHandler.class)
@Order(-1)
public class TemporaryRecordExceptionHandler {
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> invalidBody(MethodArgumentNotValidException ex) {
    var details = ex.getBindingResult().getFieldErrors().stream().map(error ->
        // The unknown-property guard is a whole-request constraint, not a JSON property.
        new ApiError.Detail("knownFieldsOnly".equals(error.getField()) ? null : error.getField(),
            "INVALID_VALUE", "The request does not satisfy its constraints.")).toList();
    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
        .body(ApiError.of("VALIDATION_FAILED", "Input validation failed.", details));
  }

  @ExceptionHandler(TemporaryRecordException.class)
  public ResponseEntity<ApiError> handle(TemporaryRecordException ex) {
    List<ApiError.Detail> details = ex.field() == null ? List.of()
        : List.of(new ApiError.Detail(ex.field(), "INVALID_VALUE", ex.getMessage()));
    return ResponseEntity.status(ex.status()).body(ApiError.of(ex.code(), ex.getMessage(), details));
  }
}
