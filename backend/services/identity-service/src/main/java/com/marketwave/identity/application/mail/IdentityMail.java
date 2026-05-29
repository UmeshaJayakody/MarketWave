package com.marketwave.identity.application.mail;

/**
 * Transactional emails identity-service sends itself (they carry secret links, so they do
 * not travel through Kafka). Published as Spring application events and delivered only
 * after the surrounding transaction commits.
 */
public sealed interface IdentityMail {

    String to();

    String firstName();

    record VerifyEmail(String to, String firstName, String link) implements IdentityMail {
    }

    record ResetPassword(String to, String firstName, String link) implements IdentityMail {
    }

    /** Security notice so the owner notices a password change they did not make. */
    record PasswordChanged(String to, String firstName) implements IdentityMail {
    }
}
