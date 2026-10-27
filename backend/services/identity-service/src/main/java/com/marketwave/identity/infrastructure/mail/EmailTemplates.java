package com.marketwave.identity.infrastructure.mail;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.commons.mail.MailContent;
import com.marketwave.commons.mail.MailImage;
import org.springframework.stereotype.Component;

/**
 * What identity's emails say: confirming an address, resetting a password, and the notice that
 * a password changed. Each goes out in MarketWave's name or, for a dealer website's customer,
 * in the dealer's; commons-mail lays them out.
 */
@Component
public class EmailTemplates {

    private static final MailImage ACCOUNT = MailImage.bundled("hero-account.jpg");
    private static final MailImage SECURITY = MailImage.bundled("hero-security.jpg");

    public MailContent verifyEmail(MailBrand brand, String firstName, String email, String link) {
        return MailContent.builder(brand, brand.marketWave() ? "Confirm your email address" : "Confirm your email for " + brand.name())
                .preheader("One click and your account is ready.")
                .hero(ACCOUNT)
                .eyebrow("Your account")
                .headline("Confirm your email address")
                .greeting(greeting(firstName))
                .paragraph(brand.marketWave()
                        ? "Welcome to MarketWave. Confirm your email so buyers and sellers know you're real, and to post ads, "
                                + "message sellers and get alerts for the vehicles you want."
                        : "Thanks for joining " + brand.name() + ". Confirm your email to pre-order vehicles, message us and "
                                + "keep the vehicles you like.")
                .fact("Email", email)
                .action("Confirm email", link)
                .note("The link works for 24 hours. If you didn't create this account, you can ignore this email.")
                .reason("You received this email because an account was created with this address on "
                        + (brand.marketWave() ? "MarketWave." : brand.name() + "'s website."))
                .build();
    }

    public MailContent resetPassword(MailBrand brand, String firstName, String email, String link) {
        return MailContent.builder(brand, "Reset your " + brand.name() + " password")
                .preheader("Choose a new password. The link works for 30 minutes.")
                .hero(SECURITY)
                .eyebrow("Account security")
                .headline("Reset your password")
                .greeting(greeting(firstName))
                .paragraph("We received a request to reset the password of your " + brand.name() + " account.")
                .fact("Account", email)
                .action("Choose a new password", link)
                .note("The link works for 30 minutes. If you didn't ask for this, ignore this email: your password stays "
                        + "the same.")
                .reason("You received this email because someone asked to reset the password of your account.")
                .build();
    }

    public MailContent passwordChanged(MailBrand brand, String firstName, String email, String resetLink) {
        return MailContent.builder(brand, "Your " + brand.name() + " password was changed")
                .preheader("Every other device was signed out.")
                .hero(SECURITY)
                .eyebrow("Account security")
                .headline("Your password was changed")
                .greeting(greeting(firstName))
                .paragraph("The password of your " + brand.name() + " account was just changed, and every other device "
                        + "was signed out.")
                .fact("Account", email)
                .paragraph("If this was you, there's nothing more to do. If it wasn't, reset your password now to lock "
                        + "the account again.")
                .action("Reset password", resetLink)
                .reason("You received this security notice because the password of your account changed. We always "
                        + "send these.")
                .build();
    }

    private static String greeting(String firstName) {
        return firstName == null || firstName.isBlank() ? "Hello," : "Hi " + firstName.strip() + ",";
    }
}
