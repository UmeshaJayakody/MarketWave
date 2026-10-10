package com.marketwave.identity.infrastructure.mail;

import com.marketwave.identity.application.IdentityProperties;
import com.marketwave.identity.application.mail.IdentityMail;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.UnsupportedEncodingException;

/**
 * Sends identity emails.
 * <ul>
 *   <li>{@code AFTER_COMMIT}: a verification email for an account whose transaction then
 *       rolled back would point at a token that does not exist.</li>
 *   <li>{@code @Async}: SMTP is slow; the HTTP response does not wait for it. With virtual
 *       threads enabled, each send runs on its own cheap virtual thread.</li>
 * </ul>
 */
@Component
public class IdentityMailer {

    private static final Logger log = LoggerFactory.getLogger(IdentityMailer.class);

    private final JavaMailSender mailSender;
    private final EmailTemplates templates;
    private final EmailBrands brands;
    private final IdentityProperties properties;

    public IdentityMailer(JavaMailSender mailSender, EmailTemplates templates, EmailBrands brands,
                          IdentityProperties properties) {
        this.mailSender = mailSender;
        this.templates = templates;
        this.brands = brands;
        this.properties = properties;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(IdentityMail mail) {
        EmailBrand brand = brands.of(mail.site());
        EmailTemplates.Rendered email = switch (mail) {
            case IdentityMail.VerifyEmail verify -> templates.verifyEmail(brand, verify.firstName(), verify.link());
            case IdentityMail.ResetPassword reset -> templates.resetPassword(brand, reset.firstName(), reset.link());
            case IdentityMail.PasswordChanged changed ->
                    templates.passwordChanged(brand, changed.firstName(), changed.resetLink());
        };
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            InternetAddress from = new InternetAddress(properties.mailFrom());
            if (!brand.marketWave()) {
                // The dealer's name, from MarketWave's address; replies go to the dealer.
                from.setPersonal(brand.name(), "UTF-8");
                if (brand.replyTo() != null) {
                    helper.setReplyTo(brand.replyTo());
                }
            }
            helper.setFrom(from);
            helper.setTo(mail.to());
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            mailSender.send(message);
        } catch (MailException | MessagingException | UnsupportedEncodingException e) {
            log.warn("Could not send '{}' email: {}", email.subject(), e.getMessage());
        }
    }
}
