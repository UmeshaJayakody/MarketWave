package com.marketwave.notification.infrastructure.mail;

import com.marketwave.notification.application.NotificationProperties;
import com.marketwave.notification.application.port.EmailSender;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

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
            helper.setFrom(properties.mailFrom());
            helper.setTo(email.to());
            helper.setSubject(rendered.subject());
            helper.setText(rendered.text(), rendered.html());
            mailSender.send(message);
        } catch (MessagingException e) {
            throw new MailSendException("Could not build the email", e);
        }
    }
}
