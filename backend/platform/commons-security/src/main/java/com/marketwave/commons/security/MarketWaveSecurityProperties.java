package com.marketwave.commons.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-service security settings, bound from {@code marketwave.security.*} in the config repo.
 *
 * @param publicGetPaths path patterns anyone may GET (catalog, ad details, published sites...)
 * @param publicPaths    path patterns open for every method (login, register, payment webhooks...)
 * @param rolesClaim     JWT claim that holds the role list
 */
@ConfigurationProperties("marketwave.security")
public record MarketWaveSecurityProperties(List<String> publicGetPaths, List<String> publicPaths, String rolesClaim) {

    public MarketWaveSecurityProperties {
        publicGetPaths = publicGetPaths == null ? List.of() : new ArrayList<>(publicGetPaths);
        publicPaths = publicPaths == null ? List.of() : new ArrayList<>(publicPaths);
        rolesClaim = rolesClaim == null ? "roles" : rolesClaim;
    }
}
