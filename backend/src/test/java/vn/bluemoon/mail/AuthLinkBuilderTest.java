package vn.bluemoon.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthLinkBuilderTest {

  private static final UUID ACCOUNT = UUID.fromString("019ac400-0000-7000-8000-0000000000a1");

  @Test
  void activationLinkCarriesAccountIdAndToken() {
    AuthLinkBuilder links = new AuthLinkBuilder("http://localhost:5173");

    assertThat(links.activationLink(ACCOUNT, "tok-123"))
        .isEqualTo("http://localhost:5173/activate?accountId=" + ACCOUNT + "&token=tok-123");
  }

  @Test
  void trailingSlashOnOriginIsIgnoredAndTokenIsEncoded() {
    AuthLinkBuilder links = new AuthLinkBuilder("https://app.example.test/");

    assertThat(links.activationLink(ACCOUNT, "a b&c"))
        .isEqualTo("https://app.example.test/activate?accountId=" + ACCOUNT + "&token=a+b%26c");
  }

  @Test
  void resetLinkCarriesOnlyTheEncodedToken() {
    AuthLinkBuilder links = new AuthLinkBuilder("http://localhost:5173");

    assertThat(links.resetLink("a b")).isEqualTo("http://localhost:5173/reset-password?token=a+b");
  }
}
