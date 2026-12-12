package vn.bluemoon.config;

import com.sendgrid.SendGrid;
import com.sendgrid.SendGridRequest;
import com.sendgrid.helpers.mail.Content;
import com.sendgrid.helpers.mail.MailMessage;
import com.sendgrid.helpers.mail.dynamic.DynamicTemplate;
import com.sendgrid.helpers.mail.helpers.Email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@Configuration
public class MailService {

  private final JavaMailSender mailSender;
  private final TemplateEngine templateEngine;
  private final String initialAdminEmail;

  @Value("${app.initial-admin.email}")
  private String initialAdminEmail;

  @Value("${app.mail.smtp.host}")
  private String mailHost;

  @Value("${app.mail.smtp.port}")
  private int mailPort;

  @Value("${app.mail.smtp.username}")
  private String mailUsername;

  @Value("${app.mail.smtp.password}")
  private String mailPassword;

  public MailService(JavaMailSender mailSender, TemplateEngine templateEngine) {
    this.mailSender = mailSender;
    this.templateEngine = templateEngine;
    this.initialAdminEmail = initialAdminEmail;
  }

  public void sendActivationEmail(Account account, String token) {
    try {
      // Use MailService or template engine to send activation email
      // The actual email sending logic follows ADR-012: Gmail SMTP with app password
      // For now, publish event; MailService configuration handles actual delivery
      // This is a placeholder implementation
      System.out.println("Sending activation email to " + account.getEmail() + " with token: " + token);
    } catch (Exception e) {
      // Log failure without exposing credentials
      // Account stays PENDING_ACTIVATION; operator can use resendActivationLink
    }
  }
}