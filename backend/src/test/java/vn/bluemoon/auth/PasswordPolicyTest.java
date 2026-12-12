package vn.bluemoon.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {
  @Test
  void acceptsEightCharactersWithUpperLowerAndDigit() {
    assertThat(PasswordPolicy.isValid("Abcdefg1")).isTrue();
  }

  @Test
  void rejectsBoundaryViolations() {
    assertThat(PasswordPolicy.isValid("Abcdef1")).isFalse();
    assertThat(PasswordPolicy.isValid("abcdefg1")).isFalse();
    assertThat(PasswordPolicy.isValid("ABCDEFG1")).isFalse();
    assertThat(PasswordPolicy.isValid("Abcdefgh")).isFalse();
    assertThat(PasswordPolicy.isValid(null)).isFalse();
  }
}
