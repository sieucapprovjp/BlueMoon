package vn.bluemoon.mail;

/**
 * Sends one plain-text email. Implementations must never throw for delivery problems and must never
 * log credentials, raw tokens, or links (ADR-006, ADR-012); they report the outcome instead.
 */
public interface EmailDelivery {

  /** Returns true only when the message was accepted by the mail server. */
  boolean send(String to, String subject, String textBody);
}
