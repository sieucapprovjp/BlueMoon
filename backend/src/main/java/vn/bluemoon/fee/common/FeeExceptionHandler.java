package vn.bluemoon.fee.common;

import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.bluemoon.common.exception.ApiError;

@RestControllerAdvice(basePackages = "vn.bluemoon.fee")
@Order(-1)
public class FeeExceptionHandler {
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> invalidBody(MethodArgumentNotValidException ex) {
    var details = ex.getBindingResult().getFieldErrors().stream()
        .map(error -> new ApiError.Detail(
            "knownFieldsOnly".equals(error.getField()) ? null : error.getField(),
            "INVALID_VALUE", "The request does not satisfy its constraints."))
        .toList();
    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
        .body(ApiError.of("VALIDATION_FAILED", "Input validation failed.", details));
  }

  @ExceptionHandler(FeeException.class)
  public ResponseEntity<ApiError> handle(FeeException ex) {
    List<ApiError.Detail> details;
    if (!ex.details().isEmpty()) {
      details = ex.details();
    } else if (ex.field() == null) {
      details = List.of();
    } else {
      details = List.of(new ApiError.Detail(ex.field(), "INVALID_VALUE", ex.getMessage()));
    }
    return ResponseEntity.status(ex.status()).body(ApiError.of(ex.code(), ex.getMessage(), details));
  }
}
