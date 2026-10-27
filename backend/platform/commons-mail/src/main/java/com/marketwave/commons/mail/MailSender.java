package com.marketwave.commons.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders and sends one email, with its pictures inside it. A picture that can't be loaded (a
 * dealer's logo that was deleted, storage that's down) is left out; the email still goes.
 */
public class MailSender {

    private static final Logger log = LoggerFactory.getLogger(MailSender.class);
    private static final int MAX_IMAGE_BYTES = 800_000;
    private static final Set<String> IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/gif");
    private static final Map<String, Picture> BUNDLED = new ConcurrentHashMap<>();

    private record Picture(byte[] bytes, String contentType) {
    }

    private final JavaMailSender mail;
    private final MailRenderer renderer;
    private final String from;
    private final HttpClient http;

    /** @param from the sending address, e.g. {@code MarketWave <no-reply@marketwave.lk>} */
    public MailSender(JavaMailSender mail, MailRenderer renderer, String from) {
        this.mail = mail;
        this.renderer = renderer;
        this.from = from;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
    }

    /**
     * @param toName shown beside the address, or null
     * @throws org.springframework.mail.MailException when the mail server refuses it
     */
    public void send(String to, String toName, MailContent content) {
        Map<MailImage, Picture> pictures = new HashMap<>();
        MailContent ready = loadPictures(content, pictures);
        RenderedMail rendered = renderer.render(ready);
        try {
            MimeMessage message = mail.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, "UTF-8");
            InternetAddress sender = new InternetAddress(from);
            if (!ready.brand().marketWave()) {
                // The dealer's name, from MarketWave's address.
                sender.setPersonal(ready.brand().name(), "UTF-8");
            }
            helper.setFrom(sender);
            if (ready.brand().replyTo() != null) {
                helper.setReplyTo(ready.brand().replyTo());
            }
            helper.setTo(toName == null || toName.isBlank() ? new InternetAddress(to) : new InternetAddress(to, toName, "UTF-8"));
            helper.setSubject(rendered.subject());
            helper.setText(rendered.text(), rendered.html());
            for (Map.Entry<String, MailImage> image : rendered.inline().entrySet()) {
                Picture picture = pictures.computeIfAbsent(image.getValue(), key -> fetch(key).orElse(null));
                if (picture != null) {
                    helper.addInline(image.getKey(), new ByteArrayResource(picture.bytes()), picture.contentType());
                }
            }
            mail.send(message);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailPreparationException("Could not build the email \"" + rendered.subject() + "\"", e);
        }
    }

    /**
     * The email as a web page, its pictures as {@code data:} addresses: for looking at an email in
     * a browser while working on it.
     */
    public String preview(MailContent content) {
        Map<MailImage, Picture> pictures = new HashMap<>();
        RenderedMail rendered = renderer.render(loadPictures(content, pictures));
        String html = rendered.html();
        for (Map.Entry<String, MailImage> image : rendered.inline().entrySet()) {
            Picture picture = pictures.computeIfAbsent(image.getValue(), key -> fetch(key).orElse(null));
            if (picture != null) {
                html = html.replace("cid:" + image.getKey(),
                        "data:" + picture.contentType() + ";base64," + Base64.getEncoder().encodeToString(picture.bytes()));
            }
        }
        return html;
    }

    /** Loads the logo and photo; the email leaves out whichever can't be loaded. */
    private MailContent loadPictures(MailContent content, Map<MailImage, Picture> pictures) {
        MailContent ready = content;
        if (ready.brand().logo() != null && !load(ready.brand().logo(), pictures)) {
            ready = ready.withBrand(ready.brand().withoutLogo());
        }
        if (ready.hero() != null && !load(ready.hero(), pictures)) {
            ready = ready.withoutHero();
        }
        return ready;
    }

    private boolean load(MailImage image, Map<MailImage, Picture> pictures) {
        Optional<Picture> picture = fetch(image);
        picture.ifPresent(found -> pictures.put(image, found));
        return picture.isPresent();
    }

    private Optional<Picture> fetch(MailImage image) {
        return switch (image) {
            case MailImage.Bundled bundled -> Optional.of(BUNDLED.computeIfAbsent(bundled.name(), MailSender::bundled));
            case MailImage.Remote remote -> remote(remote.url());
        };
    }

    private static Picture bundled(String name) {
        try {
            byte[] bytes = new ClassPathResource("mail/" + name).getContentAsByteArray();
            return new Picture(bytes, name.endsWith(".png") ? "image/png" : "image/jpeg");
        } catch (IOException e) {
            throw new IllegalStateException("Missing bundled email image " + name, e);
        }
    }

    private Optional<Picture> remote(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(4)).GET().build();
            HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            String type = response.headers().firstValue("Content-Type").orElse("").split(";")[0].strip().toLowerCase();
            try (InputStream body = response.body()) {
                if (response.statusCode() != 200 || !IMAGE_TYPES.contains(type)) {
                    log.debug("Not an image we can send ({} {}): {}", response.statusCode(), type, url);
                    return Optional.empty();
                }
                byte[] bytes = body.readNBytes(MAX_IMAGE_BYTES + 1);
                return bytes.length > MAX_IMAGE_BYTES ? Optional.empty() : Optional.of(new Picture(bytes, type));
            }
        } catch (IOException | IllegalArgumentException e) {
            log.debug("Could not load an email picture from {}: {}", url, e.getMessage());
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
}
