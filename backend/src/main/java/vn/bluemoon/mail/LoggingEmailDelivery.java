package vn.bluemoon.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Used when no SMTP host is configured: reports failure so the send-failure flow stays honest. */
public class LoggingEmailDelivery implements EmailDelivery {

  private static final Logger log = LoggerFactory.getLogger(LoggingEmailDelivery.class);

  @Override
  public boolean send(String to, String subject, String textBody) {
    log.warn("Email '{}' not sent: APP_MAIL_HOST is not configured", subject);
    return false;
  }
}
