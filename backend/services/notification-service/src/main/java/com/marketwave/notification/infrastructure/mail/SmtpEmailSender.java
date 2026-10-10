package com.marketwave.notification.infrastructure.mail;

import com.marketwave.notification.application.NotificationProperties;
import com.marketwave.notification.application.port.EmailSender;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;

/** Sends through Spring Mail (Mailpit locally, any SMTP relay in production). */
@Component
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final EmailTemplates templates;
    private final NotificationProperties properties;

    public SmtpEmailSender(JavaMailSender mailSender, EmailTemplates templates, NotificationProperties properties) {
        this.mailSender = mailSender;
        this.templates = templates;
        this.properties = properties;
    }

    @Override
    public void send(OutgoingEmail email) {
        EmailTemplates.Rendered rendered = templates.render(email);
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            InternetAddress from = new InternetAddress(properties.mailFrom());
            if (!email.brand().marketWave()) {
                // The dealer's name, from MarketWave's address; replies go to the dealer.
                from.setPersonal(email.brand().name(), "UTF-8");
                if (email.brand().replyTo() != null && !email.brand().replyTo().isBlank()) {
                    helper.setReplyTo(email.brand().replyTo());
                }
            }
            helper.setFrom(from);
            helper.setTo(email.to());
            helper.setSubject(rendered.subject());
            helper.setText(rendered.text(), rendered.html());
            mailSender.send(message);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailSendException("Could not build the email", e);
        }
    }
}
