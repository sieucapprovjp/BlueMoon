package vn.bluemoon.auth;

/** ADR-012: at least 8 characters with an uppercase letter, a lowercase letter, and a digit. */
public final class PasswordPolicy {
  private PasswordPolicy() {}

  public static boolean isValid(String password) {
    if (password == null || password.length() < 8) {
      return false;
    }
    boolean upper = false;
    boolean lower = false;
    boolean digit = false;
    for (int i = 0; i < password.length(); i++) {
      char c = password.charAt(i);
      upper |= Character.isUpperCase(c);
      lower |= Character.isLowerCase(c);
      digit |= Character.isDigit(c);
    }
    return upper && lower && digit;
  }
}
