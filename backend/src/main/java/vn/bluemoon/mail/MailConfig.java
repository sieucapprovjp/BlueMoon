package vn.bluemoon.mail;

import java.util.Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Backend-only mail settings (ADR-012). Values come from environment variables; a blank host selects
 * the logging fallback, so the application starts without email configured.
 */
@Configuration
public class MailConfig {

  private static final int TIMEOUT_MILLIS = 10_000;

  @Bean
  EmailDelivery emailDelivery(
      @Value("${app.mail.host:}") String host,
      @Value("${app.mail.port:587}") int port,
      @Value("${app.mail.username:}") String username,
      @Value("${app.mail.password:}") String password,
      @Value("${app.mail.from:}") String from,
      @Value("${app.mail.starttls:true}") boolean startTls) {
    if (host.isBlank()) {
      return new LoggingEmailDelivery();
    }
    JavaMailSenderImpl sender = new JavaMailSenderImpl();
    sender.setHost(host.trim());
    sender.setPort(port);
    sender.setDefaultEncoding("UTF-8");
    boolean authenticated = !username.isBlank();
    if (authenticated) {
      sender.setUsername(username.trim());
      sender.setPassword(password);
    }
    Properties props = sender.getJavaMailProperties();
    props.put("mail.smtp.auth", String.valueOf(authenticated));
    props.put("mail.smtp.starttls.enable", String.valueOf(startTls));
    props.put("mail.smtp.starttls.required", String.valueOf(startTls));
    props.put("mail.smtp.connectiontimeout", String.valueOf(TIMEOUT_MILLIS));
    props.put("mail.smtp.timeout", String.valueOf(TIMEOUT_MILLIS));
    props.put("mail.smtp.writetimeout", String.valueOf(TIMEOUT_MILLIS));
    String sentFrom = from.isBlank() ? username : from;
    return new SmtpEmailDelivery(sender, sentFrom.trim());
  }
}
