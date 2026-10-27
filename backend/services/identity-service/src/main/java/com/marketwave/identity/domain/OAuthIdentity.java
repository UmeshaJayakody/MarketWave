package com.marketwave.identity.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

/** Links an external identity (provider + subject) to a local account. */
@Entity
@Table(name = "oauth_identities")
public class OAuthIdentity extends BaseEntity {

    public static final String GOOGLE = "google";

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "provider", nullable = false)
    private String provider;

    @Column(name = "subject", nullable = false)
    private String subject;

    @Column(name = "email")
    private String email;

    protected OAuthIdentity() {
    }

    public OAuthIdentity(UUID userId, String provider, String subject, String email) {
        super(UuidV7.generate());
        this.userId = userId;
        this.provider = provider;
        this.subject = subject;
        this.email = email;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getProvider() {
        return provider;
    }

    public String getSubject() {
        return subject;
    }
}
