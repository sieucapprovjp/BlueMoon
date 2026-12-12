package vn.bluemoon.auth;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.bluemoon.common.exception.ApiError;

/** Scoped to the auth controllers so other lanes' handlers stay untouched. */
@RestControllerAdvice(assignableTypes = {AuthController.class, AccountActivationController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthExceptionHandler {
  @ExceptionHandler(AuthException.class)
  ResponseEntity<ApiError> handle(AuthException ex) {
    return ResponseEntity.status(ex.status()).body(ApiError.of(ex.code(), ex.getMessage()));
  }
}
