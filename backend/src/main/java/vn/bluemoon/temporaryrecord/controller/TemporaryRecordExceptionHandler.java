package vn.bluemoon.temporaryrecord.controller;

import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.bluemoon.common.exception.ApiError;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordException;

@RestControllerAdvice(basePackageClasses = TemporaryRecordExceptionHandler.class)
@Order(-1)
public class TemporaryRecordExceptionHandler {
  @ExceptionHandler(TemporaryRecordException.class)
  public ResponseEntity<ApiError> handle(TemporaryRecordException ex) {
    List<ApiError.Detail> details = ex.field() == null ? List.of()
        : List.of(new ApiError.Detail(ex.field(), "INVALID_VALUE", ex.getMessage()));
    return ResponseEntity.status(ex.status()).body(ApiError.of(ex.code(), ex.getMessage(), details));
  }
}
