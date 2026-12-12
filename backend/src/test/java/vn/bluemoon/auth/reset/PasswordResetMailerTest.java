package vn.bluemoon.auth.reset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.bluemoon.mail.AuthLinkBuilder;
import vn.bluemoon.mail.EmailDelivery;

class PasswordResetMailerTest {
  private final EmailDelivery delivery = mock(EmailDelivery.class);
  private final PasswordResetMailer mailer =
      new PasswordResetMailer(delivery, new AuthLinkBuilder("http://localhost:5173"), Runnable::run);

  @Test
  void emailsTheFrontendResetLink() {
    when(delivery.send(anyString(), anyString(), anyString())).thenReturn(true);

    mailer.sendLater(new PasswordResetService.ResetLink("staff@example.com", "tok-1"));

    ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
    verify(delivery).send(eq("staff@example.com"), eq(PasswordResetMailer.SUBJECT), body.capture());
    assertThat(body.getValue()).contains("http://localhost:5173/reset-password?token=tok-1").contains("24 giờ");
  }

  @Test
  void aDeliveryFailureNeverEscapes() {
    when(delivery.send(anyString(), anyString(), anyString())).thenThrow(new IllegalStateException("smtp down"));

    assertThatCode(() -> mailer.sendLater(new PasswordResetService.ResetLink("a@b.co", "t")))
        .doesNotThrowAnyException();
  }
}
