package vn.bluemoon.residentaccount;

import org.springframework.http.HttpStatus;
import vn.bluemoon.auth.AuthException;

public class ResidentAccountException extends AuthException {
  public ResidentAccountException(HttpStatus status, String code, String message) {
    super(status, code, message);
  }
}
