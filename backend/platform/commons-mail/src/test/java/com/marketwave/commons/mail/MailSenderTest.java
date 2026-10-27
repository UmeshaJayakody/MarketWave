package com.marketwave.commons.mail;

import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimePart;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MailSenderTest {

    /** Keeps what would have been sent. */
    static class Outbox extends JavaMailSenderImpl {
        final List<MimeMessage> sent = new ArrayList<>();

        @Override
        public void send(MimeMessage message) {
            try {
                // What sending does first: the headers and parts take their final form.
                message.saveChanges();
            } catch (MessagingException e) {
                throw new IllegalStateException(e);
            }
            sent.add(message);
        }
    }

    private final Outbox outbox = new Outbox();
    private final MailSender sender = new MailSender(outbox,
            new MailRenderer("Motionstack", "http://localhost:3000", Clock.systemUTC()), "MarketWave <no-reply@marketwave.test>");

    @Test
    void picturesTravelInsideTheEmail() throws Exception {
        sender.send("hiruni@example.com", "Hiruni", MailContent.builder(MailBrand.marketWave("http://localhost:3000"),
                "Confirm your email address").hero(MailImage.bundled("hero-account.jpg")).build());

        MimeMessage message = outbox.sent.getFirst();
        assertThat(((InternetAddress) message.getFrom()[0]).getPersonal()).isEqualTo("MarketWave");
        assertThat(((InternetAddress) message.getAllRecipients()[0]).getPersonal()).isEqualTo("Hiruni");
        assertThat(contentIds(message)).contains("<logo>", "<hero>", "<footer-logo>");
    }

    @Test
    void aPictureThatWontLoadIsLeftOutAndTheEmailStillGoes() throws Exception {
        MailBrand dealer = MailBrand.dealer("Colombo Prestige Motors", "http://127.0.0.1:9/logo.png", "#0f766e",
                "http://colombo-prestige.localhost:3000", null, "sales@colombo.example");

        sender.send("hiruni@example.com", null, MailContent.builder(dealer, "BYD Atto 3: At the port")
                .hero(MailImage.remote("http://127.0.0.1:9/ad.jpg")).build());

        MimeMessage message = outbox.sent.getFirst();
        assertThat(((InternetAddress) message.getFrom()[0]).getPersonal()).isEqualTo("Colombo Prestige Motors");
        assertThat(((InternetAddress) message.getReplyTo()[0]).getAddress()).isEqualTo("sales@colombo.example");
        assertThat(contentIds(message)).isEmpty();
        assertThat(html(message)).contains("Colombo Prestige Motors").doesNotContain("cid:");
    }

    private static List<String> contentIds(Part part) throws Exception {
        List<String> ids = new ArrayList<>();
        if (part instanceof MimePart mime && mime.getContentID() != null) {
            ids.add(mime.getContentID());
        }
        if (part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                ids.addAll(contentIds(multipart.getBodyPart(i)));
            }
        }
        return ids;
    }

    private static String html(Part part) throws Exception {
        if (part.isMimeType("text/html")) {
            return (String) part.getContent();
        }
        if (part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart body = multipart.getBodyPart(i);
                String html = html(body);
                if (html != null) {
                    return html;
                }
            }
        }
        return null;
    }
}
