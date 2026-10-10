package com.marketwave.identity.application;

import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.identity.application.port.DealerSites;
import com.marketwave.identity.application.port.DealerSites.DealerSite;
import com.marketwave.identity.domain.User;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

/**
 * Which dealer website a request comes from. The frontend sets {@code X-MarketWave-Site} to the
 * site's handle on a dealer's own address; without it the request is MarketWave's. Accounts made
 * on a site belong to that site only.
 */
@Service
public class CustomerSites {

    public static final String HEADER = "X-MarketWave-Site";

    private final DealerSites sites;
    private final IdentityProperties properties;

    public CustomerSites(DealerSites sites, IdentityProperties properties) {
        this.sites = sites;
        this.properties = properties;
    }

    /** "colombo-prestige", or null for MarketWave. */
    public static String normalize(String handle) {
        return handle == null || handle.isBlank() ? null : handle.strip().toLowerCase(Locale.ROOT);
    }

    /** The site a request names, or empty for MarketWave; an unknown site is a 404. */
    public Optional<DealerSite> resolve(String handle) {
        String normalized = normalize(handle);
        if (normalized == null) {
            return Optional.empty();
        }
        return Optional.of(sites.find(normalized).orElseThrow(() -> new NotFoundException("Site", normalized)));
    }

    /** Like {@link #resolve}, for signing up and signing in: the dealer must take customer accounts. */
    public Optional<DealerSite> requireOpen(String handle) {
        Optional<DealerSite> site = resolve(handle);
        site.filter(found -> !found.open()).ifPresent(found -> {
            throw new ForbiddenException("ACCOUNTS_CLOSED", found.name() + " isn't taking customer accounts on its website");
        });
        return site;
    }

    /** Where this account's links go: the dealer's site for its customers, MarketWave for everyone else. */
    public String linkBase(User user) {
        return user.isCustomer() ? sites.urlOf(user.getSiteHandle()) : properties.frontendUrl();
    }
}
