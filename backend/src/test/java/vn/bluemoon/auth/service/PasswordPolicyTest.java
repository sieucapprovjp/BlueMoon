package vn.bluemoon.auth.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {
  private final PasswordPolicy policy = new PasswordPolicy();

  @Test
  void acceptsMinimumPasswordComposition() {
    assertTrue(policy.isValid("Abcdefg1"));
  }

  @Test
  void rejectsMissingCompositionOrLength() {
    assertFalse(policy.isValid("abcdefgh"));
    assertFalse(policy.isValid("abcdefg1"));
    assertFalse(policy.isValid("ABCDEFG1"));
    assertFalse(policy.isValid("Abcdefg"));
    assertFalse(policy.isValid(null));
  }
}
