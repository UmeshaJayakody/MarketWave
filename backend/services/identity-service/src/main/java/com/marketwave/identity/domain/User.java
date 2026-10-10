package com.marketwave.identity.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The account aggregate. State changes go through intention-revealing methods
 * ({@link #recordFailedLogin}, {@link #suspend}...) so the rules live here rather than in
 * whichever service happens to touch the row.
 */
@Entity
@Table(name = "users")
@SecondaryTable(name = "user_settings", pkJoinColumns = @PrimaryKeyJoinColumn(name = "user_id"))
public class User extends BaseEntity {

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private UserStatus status;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "phone")
    private String phone;

    @Column(name = "country", nullable = false)
    private String country;

    @Column(name = "city")
    private String city;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    /** The dealer's store whose website this customer account belongs to; null for MarketWave accounts. */
    @Column(name = "site_id", updatable = false)
    private UUID siteId;

    @Column(name = "site_handle", updatable = false)
    private String siteHandle;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Set<Role> roles = new HashSet<>();

    @Embedded
    private UserSettings settings;

    protected User() {
    }

    private User(String email, String passwordHash, String firstName, String lastName, String phone,
                 String country, String city, Set<Role> roles) {
        super(UuidV7.generate());
        this.email = Emails.normalize(email);
        this.passwordHash = passwordHash;
        this.status = UserStatus.ACTIVE;
        this.firstName = firstName.trim();
        this.lastName = blankToNull(lastName);
        this.phone = blankToNull(phone);
        this.country = country.toUpperCase();
        this.city = blankToNull(city);
        this.roles = new HashSet<>(roles);
        this.settings = UserSettings.defaults(Countries.defaultCurrency(this.country));
    }

    /** A new account from the sign-up form; the email is unverified until the link is clicked. */
    public static User register(String email, String passwordHash, String firstName, String lastName, String phone,
                                String country, String city, boolean seller) {
        Set<Role> roles = seller ? EnumSet.of(Role.BUYER, Role.SELLER) : EnumSet.of(Role.BUYER);
        return new User(email, passwordHash, firstName, lastName, phone, country, city, roles);
    }

    /**
     * A customer of one dealer's website, from the sign-up form there. The account works on
     * that site only: not on MarketWave, and not on other dealers' sites.
     */
    public static User registerCustomer(UUID siteId, String siteHandle, String email, String passwordHash,
                                        String firstName, String lastName, String phone, String country, String city) {
        User user = new User(email, passwordHash, firstName, lastName, phone, country, city, EnumSet.of(Role.CUSTOMER));
        user.siteId = siteId;
        user.siteHandle = siteHandle;
        return user;
    }

    /** A new account from Google sign-in: no password, and Google has verified the email. */
    public static User registerFromGoogle(String email, String firstName, String lastName, String avatarUrl,
                                          String country, Instant now) {
        User user = new User(email, null, firstName, lastName, null, country, null, EnumSet.of(Role.BUYER));
        user.avatarUrl = avatarUrl;
        user.emailVerifiedAt = now;
        return user;
    }

    // ── Authentication ──────────────────────────────────────────────────────────────────

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    /** Counts a wrong password; after {@code maxAttempts} the account locks for {@code lockFor}. */
    public void recordFailedLogin(Instant now, int maxAttempts, Duration lockFor) {
        failedLoginAttempts++;
        if (failedLoginAttempts >= maxAttempts) {
            lockedUntil = now.plus(lockFor);
            failedLoginAttempts = 0;
        }
    }

    public void recordSuccessfulLogin(Instant now) {
        failedLoginAttempts = 0;
        lockedUntil = null;
        lastLoginAt = now;
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
    }

    public void verifyEmail(Instant now) {
        if (emailVerifiedAt == null) {
            emailVerifiedAt = now;
        }
    }

    // ── Profile and roles ───────────────────────────────────────────────────────────────

    public void updateProfile(String firstName, String lastName, String phone, String country, String city,
                              String avatarUrl) {
        this.firstName = firstName.trim();
        this.lastName = blankToNull(lastName);
        this.phone = blankToNull(phone);
        this.country = country.toUpperCase();
        this.city = blankToNull(city);
        this.avatarUrl = blankToNull(avatarUrl);
    }

    /** "Start selling": any buyer can become a seller. Returns false if they already were one. */
    public boolean becomeSeller() {
        requireMarketWaveAccount();
        return roles.add(Role.SELLER);
    }

    public void replaceRoles(Set<Role> newRoles) {
        requireMarketWaveAccount();
        if (newRoles.isEmpty()) {
            throw new BusinessRuleException("ROLES_REQUIRED", "A user needs at least one role");
        }
        if (newRoles.contains(Role.CUSTOMER)) {
            throw new BusinessRuleException("CUSTOMER_ROLE", "Only a dealer website's own accounts are customers");
        }
        roles.clear();
        roles.addAll(newRoles);
        roles.add(Role.BUYER);
    }

    public void suspend() {
        if (status == UserStatus.SUSPENDED) {
            throw new BusinessRuleException("ALREADY_SUSPENDED", "This account is already suspended");
        }
        status = UserStatus.SUSPENDED;
    }

    public void reactivate() {
        if (status == UserStatus.ACTIVE) {
            throw new BusinessRuleException("ALREADY_ACTIVE", "This account is already active");
        }
        status = UserStatus.ACTIVE;
        failedLoginAttempts = 0;
        lockedUntil = null;
    }

    private void requireMarketWaveAccount() {
        if (isCustomer()) {
            throw new BusinessRuleException("WEBSITE_ACCOUNT", "This account belongs to a dealer's website");
        }
    }

    // ── Read access ─────────────────────────────────────────────────────────────────────

    /** A customer of one dealer's website rather than a MarketWave account. */
    public boolean isCustomer() {
        return siteId != null;
    }

    public UUID getSiteId() {
        return siteId;
    }

    public String getSiteHandle() {
        return siteHandle;
    }

    public String displayName() {
        return lastName == null ? firstName : firstName + " " + lastName;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserStatus getStatus() {
        return status;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhone() {
        return phone;
    }

    public String getCountry() {
        return country;
    }

    public String getCity() {
        return city;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    public Set<Role> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    public UserSettings getSettings() {
        return settings;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
