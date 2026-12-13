package vn.bluemoon.auth.service;

import org.springframework.stereotype.Component;
import vn.bluemoon.auth.exception.InvalidPasswordException;

/** ADR-012: minimum 8 characters with at least one uppercase, one lowercase letter, and one digit. */
@Component
public class PasswordPolicy {

  public void validate(String password) {
    if (password == null || password.length() < 8) {
      throw new InvalidPasswordException("Password must be at least 8 characters long.");
    }
    boolean hasUpper = false;
    boolean hasLower = false;
    boolean hasDigit = false;
    for (int i = 0; i < password.length(); i++) {
      char c = password.charAt(i);
      if (Character.isUpperCase(c)) {
        hasUpper = true;
      } else if (Character.isLowerCase(c)) {
        hasLower = true;
      } else if (Character.isDigit(c)) {
        hasDigit = true;
      }
    }
    if (!hasUpper || !hasLower || !hasDigit) {
      throw new InvalidPasswordException(
          "Password must contain at least one uppercase letter, one lowercase letter, and one digit.");
    }
  }

  public boolean isValid(String password) {
    try {
      validate(password);
      return true;
    } catch (InvalidPasswordException e) {
      return false;
    }
  }
}
