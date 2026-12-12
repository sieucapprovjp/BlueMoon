package vn.bluemoon.activation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.bluemoon.mail.AuthLinkBuilder;
import vn.bluemoon.mail.EmailDelivery;

class MailActivationEmailAdapterTest {

  private static final UUID ACCOUNT = UUID.fromString("019ac400-0000-7000-8000-0000000000a1");

  private final EmailDelivery delivery = mock(EmailDelivery.class);
  private final MailActivationEmailAdapter adapter =
      new MailActivationEmailAdapter(delivery, new AuthLinkBuilder("http://localhost:5173"));

  @Test
  void sendsTheFrontendActivationLinkAndReportsSuccess() {
    when(delivery.send(anyString(), anyString(), anyString())).thenReturn(true);

    boolean sent = adapter.sendActivationEmail(ACCOUNT, "staff@example.com", "tok-123");

    ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
    verify(delivery).send(eq("staff@example.com"), eq(MailActivationEmailAdapter.SUBJECT), body.capture());
    assertThat(sent).isTrue();
    assertThat(body.getValue())
        .contains("http://localhost:5173/activate?accountId=" + ACCOUNT + "&token=tok-123")
        .contains("24 giờ");
  }

  @Test
  void reportsFailureWhenDeliveryFails() {
    when(delivery.send(anyString(), anyString(), anyString())).thenReturn(false);

    assertThat(adapter.sendActivationEmail(ACCOUNT, "staff@example.com", "tok")).isFalse();
  }
}
