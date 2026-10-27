package com.marketwave.notification.infrastructure.mail;

import com.marketwave.commons.mail.MailSender;
import com.marketwave.notification.application.port.EmailSender;
import org.springframework.stereotype.Component;

/** Sends through Spring Mail (Mailpit locally, Gmail or any SMTP relay when configured), in commons-mail's layout. */
@Component
public class SmtpEmailSender implements EmailSender {

    private final MailSender sender;
    private final EmailTemplates templates;

    public SmtpEmailSender(MailSender sender, EmailTemplates templates) {
        this.sender = sender;
        this.templates = templates;
    }

    @Override
    public void send(OutgoingEmail email) {
        sender.send(email.to(), email.recipientName(), templates.content(email));
    }
}
