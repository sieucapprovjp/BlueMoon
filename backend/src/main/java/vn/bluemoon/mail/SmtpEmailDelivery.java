package vn.bluemoon.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/** SMTP delivery (ADR-012: Gmail SMTP, or a local capture service such as Mailpit). */
public class SmtpEmailDelivery implements EmailDelivery {

  private static final Logger log = LoggerFactory.getLogger(SmtpEmailDelivery.class);

  private final JavaMailSender mailSender;
  private final String from;

  public SmtpEmailDelivery(JavaMailSender mailSender, String from) {
    this.mailSender = mailSender;
    this.from = from;
  }

  @Override
  public boolean send(String to, String subject, String textBody) {
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(from);
    message.setTo(to);
    message.setSubject(subject);
    message.setText(textBody);
    try {
      mailSender.send(message);
      return true;
    } catch (MailException ex) {
      // Log only the failure type: the exception message can echo server replies or addresses.
      log.warn("SMTP delivery failed for subject='{}' (cause: {})", subject, ex.getClass().getSimpleName());
      return false;
    }
  }
}
