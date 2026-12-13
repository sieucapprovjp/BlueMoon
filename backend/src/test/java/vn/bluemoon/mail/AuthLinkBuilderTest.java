package vn.bluemoon.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthLinkBuilderTest {

  @Test
  void activationLinkContainsAccountIdAndEncodedToken() {
    UUID accountId = UUID.fromString("fe315434-91c1-4b62-9e5d-406261eab722");
    AuthLinkBuilder links = new AuthLinkBuilder("https://bluemoon.example/");

    assertEquals("https://bluemoon.example/activate?accountId=" + accountId + "&token=abc%2B123%3D",
        links.activationLink(accountId, "abc+123="));
  }

  @Test
  void resetLinkUsesResetPageAndEncodedToken() {
    AuthLinkBuilder links = new AuthLinkBuilder("https://bluemoon.example/");

    assertEquals("https://bluemoon.example/reset-password?token=abc%2B123%3D",
        links.resetLink("abc+123="));
  }
}
