package com.marketwave.identity.infrastructure.mail;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.identity.application.IdentityProperties;
import com.marketwave.identity.application.port.DealerSites;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The brand for an account's emails: MarketWave's, or its dealer's (name, logo, colour, sign-off),
 * read from site-service. If the dealer's details can't be read the email still goes, with the
 * site's address as its name.
 */
@Component
public class EmailBrands {

    private static final Logger log = LoggerFactory.getLogger(EmailBrands.class);

    private final DealerSites sites;
    private final IdentityProperties properties;

    public EmailBrands(DealerSites sites, IdentityProperties properties) {
        this.sites = sites;
        this.properties = properties;
    }

    /** @param site a dealer website's handle, or null for MarketWave */
    public MailBrand of(String site) {
        if (site == null) {
            return MailBrand.marketWave(properties.frontendUrl());
        }
        try {
            return sites.find(site)
                    .map(found -> MailBrand.dealer(found.name(), found.logoUrl(), found.primary(), found.url(),
                            found.signOff(), found.email()))
                    .orElseGet(() -> plain(site));
        } catch (RuntimeException e) {
            log.warn("Could not read dealer site {} for an email; sending it unbranded: {}", site, e.getMessage());
            return plain(site);
        }
    }

    private MailBrand plain(String site) {
        return MailBrand.dealer(site, null, null, sites.urlOf(site), null, null);
    }
}
