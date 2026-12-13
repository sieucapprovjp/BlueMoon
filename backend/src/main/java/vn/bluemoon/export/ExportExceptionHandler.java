package vn.bluemoon.export;

import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.bluemoon.common.exception.ApiError;

@RestControllerAdvice(basePackages = "vn.bluemoon.export")
@Order(-1)
public class ExportExceptionHandler {
  @ExceptionHandler(ExportException.class)
  public ResponseEntity<ApiError> handle(ExportException ex) {
    return ResponseEntity.status(ex.status()).body(ex.body());
  }
}
