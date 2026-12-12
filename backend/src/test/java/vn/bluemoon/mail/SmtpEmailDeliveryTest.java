package vn.bluemoon.mail;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayInputStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class SmtpEmailDeliveryTest {

  private static EmailDelivery delivery(int port) {
    return new MailConfig().emailDelivery("127.0.0.1", port, "", "", "no-reply@example.test", false);
  }

  @Test
  void deliversAUtf8MessageToTheSmtpServer() throws Exception {
    try (FakeSmtpServer server = new FakeSmtpServer()) {
      boolean sent = delivery(server.port()).send("staff@example.com", "Kích hoạt", "Xin chào\nhttp://x/y?a=1&b=2");

      assertThat(sent).isTrue();
      FakeSmtpServer.Received received = server.messages().get(0);
      assertThat(received.recipient()).isEqualTo("staff@example.com");
      MimeMessage parsed = new MimeMessage(
          Session.getInstance(new Properties()),
          new ByteArrayInputStream(received.data().getBytes(StandardCharsets.UTF_8)));
      assertThat(parsed.getSubject()).isEqualTo("Kích hoạt");
      assertThat(parsed.getContent().toString()).contains("Xin chào").contains("http://x/y?a=1&b=2");
      assertThat(parsed.getFrom()[0].toString()).isEqualTo("no-reply@example.test");
    }
  }

  @Test
  void reportsFailureWhenTheServerIsUnreachable() throws Exception {
    int closedPort;
    try (ServerSocket socket = new ServerSocket(0)) {
      closedPort = socket.getLocalPort();
    }

    assertThat(delivery(closedPort).send("staff@example.com", "s", "b")).isFalse();
  }

  @Test
  void blankHostFallsBackToTheLoggingDeliveryThatReportsFailure() {
    EmailDelivery fallback = new MailConfig().emailDelivery("  ", 587, "", "", "", true);

    assertThat(fallback).isInstanceOf(LoggingEmailDelivery.class);
    assertThat(fallback.send("staff@example.com", "s", "b")).isFalse();
  }
}
