package com.marketwave.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Per-user preferences, stored in the {@code user_settings} secondary table. */
@Embeddable
public class UserSettings {

    @Column(name = "language", table = "user_settings", nullable = false)
    private String language = "en";

    @Column(name = "currency", table = "user_settings", nullable = false)
    private String currency = "LKR";

    @Column(name = "theme", table = "user_settings", nullable = false)
    private String theme = "system";

    @Column(name = "email_notifications", table = "user_settings", nullable = false)
    private boolean emailNotifications = true;

    @Column(name = "marketing_emails", table = "user_settings", nullable = false)
    private boolean marketingEmails = false;

    protected UserSettings() {
    }

    public static UserSettings defaults(String currency) {
        UserSettings settings = new UserSettings();
        if (currency != null) {
            settings.currency = currency;
        }
        return settings;
    }

    public void update(String language, String currency, String theme, boolean emailNotifications,
                       boolean marketingEmails) {
        this.language = language;
        this.currency = currency;
        this.theme = theme;
        this.emailNotifications = emailNotifications;
        this.marketingEmails = marketingEmails;
    }

    public String language() {
        return language;
    }

    public String currency() {
        return currency;
    }

    public String theme() {
        return theme;
    }

    public boolean emailNotifications() {
        return emailNotifications;
    }

    public boolean marketingEmails() {
        return marketingEmails;
    }
}
