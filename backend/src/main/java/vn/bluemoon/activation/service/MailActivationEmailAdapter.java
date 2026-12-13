package vn.bluemoon.activation.service;

import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.bluemoon.mail.AuthLinkBuilder;
import vn.bluemoon.mail.EmailDelivery;

/** Emails the 24-hour activation link (FR-AUTH-007, ADR-005, ADR-012). */
@Component
public class MailActivationEmailAdapter implements ActivationEmailAdapter {

  static final String SUBJECT = "Kích hoạt tài khoản BlueMoon";

  private final EmailDelivery emailDelivery;
  private final AuthLinkBuilder links;

  public MailActivationEmailAdapter(EmailDelivery emailDelivery, AuthLinkBuilder links) {
    this.emailDelivery = emailDelivery;
    this.links = links;
  }

  @Override
  public boolean sendActivationEmail(UUID accountId, String email, String activationToken) {
    String body = "Xin chào,\n\n"
        + "Tài khoản BlueMoon của bạn đã được tạo. Mở liên kết sau để đặt mật khẩu và kích hoạt "
        + "(liên kết dùng một lần, có hiệu lực 24 giờ):\n\n"
        + links.activationLink(accountId, activationToken) + "\n\n"
        + "Nếu bạn không mong đợi email này, hãy bỏ qua nó.\n";
    return emailDelivery.send(email, SUBJECT, body);
  }
}
