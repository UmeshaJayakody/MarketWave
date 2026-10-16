package com.marketwave.identity.infrastructure.mail;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.commons.mail.MailContent;
import com.marketwave.commons.mail.MailSender;
import com.marketwave.identity.application.mail.IdentityMail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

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

    private final MailSender sender;
    private final EmailTemplates templates;
    private final EmailBrands brands;

    public IdentityMailer(MailSender sender, EmailTemplates templates, EmailBrands brands) {
        this.sender = sender;
        this.templates = templates;
        this.brands = brands;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(IdentityMail mail) {
        MailBrand brand = brands.of(mail.site());
        MailContent email = switch (mail) {
            case IdentityMail.VerifyEmail verify -> templates.verifyEmail(brand, verify.firstName(), verify.to(), verify.link());
            case IdentityMail.ResetPassword reset -> templates.resetPassword(brand, reset.firstName(), reset.to(), reset.link());
            case IdentityMail.PasswordChanged changed ->
                    templates.passwordChanged(brand, changed.firstName(), changed.to(), changed.resetLink());
        };
        try {
            sender.send(mail.to(), mail.firstName(), email);
        } catch (MailException e) {
            log.warn("Could not send '{}' email: {}", email.subject(), e.getMessage());
        }
    }
}
