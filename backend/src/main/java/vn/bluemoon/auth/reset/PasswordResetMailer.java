package vn.bluemoon.auth.reset;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import vn.bluemoon.mail.AuthLinkBuilder;
import vn.bluemoon.mail.EmailDelivery;

/**
 * Emails the reset link off the request thread so response time cannot reveal whether the submitted
 * address belongs to an account (FR-AUTH-015, anti-enumeration).
 */
@Component
public class PasswordResetMailer {

  static final String SUBJECT = "Đặt lại mật khẩu BlueMoon";
  private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);

  private final EmailDelivery delivery;
  private final AuthLinkBuilder links;
  private final Executor executor;

  public PasswordResetMailer(EmailDelivery delivery, AuthLinkBuilder links,
      @Qualifier("passwordResetMailExecutor") Executor executor) {
    this.delivery = delivery;
    this.links = links;
    this.executor = executor;
  }

  public void sendLater(PasswordResetService.ResetLink link) {
    try {
      executor.execute(() -> send(link));
    } catch (RejectedExecutionException ex) {
      log.warn("Password reset email dropped: the mail queue is full");
    }
  }

  void send(PasswordResetService.ResetLink link) {
    String body = "Xin chào,\n\n"
        + "Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản BlueMoon của bạn. Mở liên kết sau để "
        + "chọn mật khẩu mới (liên kết dùng một lần, có hiệu lực 24 giờ):\n\n"
        + links.resetLink(link.rawToken()) + "\n\n"
        + "Nếu bạn không yêu cầu, hãy bỏ qua email này; mật khẩu hiện tại vẫn được giữ nguyên.\n";
    try {
      if (!delivery.send(link.email(), SUBJECT, body)) {
        log.warn("Password reset email was not sent");
      }
    } catch (RuntimeException ex) {
      log.warn("Password reset email failed (cause: {})", ex.getClass().getSimpleName());
    }
  }
}
