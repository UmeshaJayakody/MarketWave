package com.marketwave.commons.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-service security settings, bound from {@code marketwave.security.*} in the config repo.
 *
 * @param publicGetPaths path patterns anyone may GET (catalog, ad details, published sites...)
 * @param publicPaths    path patterns open for every method (login, register, payment webhooks...)
 * @param customerPaths  what a dealer website's customer may call, as {@code "METHOD /pattern"} or
 *                       {@code "/pattern"} for any method; their tokens are refused everywhere else
 * @param rolesClaim     JWT claim that holds the role list
 */
@ConfigurationProperties("marketwave.security")
public record MarketWaveSecurityProperties(List<String> publicGetPaths, List<String> publicPaths,
                                           List<String> customerPaths, String rolesClaim) {

    public MarketWaveSecurityProperties {
        publicGetPaths = publicGetPaths == null ? List.of() : new ArrayList<>(publicGetPaths);
        publicPaths = publicPaths == null ? List.of() : new ArrayList<>(publicPaths);
        customerPaths = customerPaths == null ? List.of() : new ArrayList<>(customerPaths);
        rolesClaim = rolesClaim == null ? "roles" : rolesClaim;
    }
}
