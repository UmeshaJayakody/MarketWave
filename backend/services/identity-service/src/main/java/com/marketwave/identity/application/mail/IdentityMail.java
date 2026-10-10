package com.marketwave.identity.application.mail;

/**
 * Transactional emails identity-service sends itself (they carry secret links, so they do
 * not travel through Kafka). Published as Spring application events and delivered only
 * after the surrounding transaction commits.
 */
public sealed interface IdentityMail {

    String to();

    String firstName();

    /** The dealer website the account belongs to (its handle): the email comes in the dealer's name. Null for MarketWave. */
    String site();

    record VerifyEmail(String to, String firstName, String site, String link) implements IdentityMail {
    }

    record ResetPassword(String to, String firstName, String site, String link) implements IdentityMail {
    }

    /** Security notice so the owner notices a password change they did not make; links to "forgot password". */
    record PasswordChanged(String to, String firstName, String site, String resetLink) implements IdentityMail {
    }
}
