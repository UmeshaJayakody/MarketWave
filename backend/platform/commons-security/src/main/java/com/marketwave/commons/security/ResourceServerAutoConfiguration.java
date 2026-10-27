package com.marketwave.commons.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * Makes every servlet service a stateless OAuth2 resource server: requests carry an RS256
 * JWT issued by identity-service and are verified locally against its public JWKS (no
 * shared secret, no call to identity-service per request). The gateway checks tokens too;
 * services check again (defense in depth) because they are reachable inside the network.
 */
@AutoConfiguration(beforeName = {
        "org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
        "org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration"})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(MarketWaveSecurityProperties.class)
public class ResourceServerAutoConfiguration {

    private static final String[] ALWAYS_PUBLIC = {
            "/actuator/health/**", "/actuator/info", "/actuator/prometheus",
            "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error"
    };

    @Bean
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, MarketWaveSecurityProperties properties,
                                               RolesJwtAuthenticationConverter jwtConverter) throws Exception {
        ProblemJsonSecurityHandlers problemHandlers = new ProblemJsonSecurityHandlers();
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(ALWAYS_PUBLIC).permitAll();
                    toArray(properties.publicGetPaths()).ifPresent(p -> auth.requestMatchers(HttpMethod.GET, p).permitAll());
                    toArray(properties.publicPaths()).ifPresent(p -> auth.requestMatchers(p).permitAll());
                    for (String entry : properties.customerPaths()) {
                        CustomerPath path = CustomerPath.parse(entry);
                        auth.requestMatchers(path.method(), path.pattern()).authenticated();
                    }
                    // A dealer website's customer only gets the paths above.
                    auth.anyRequest().access(AuthorizationManagers.allOf(
                            AuthenticatedAuthorizationManager.authenticated(),
                            AuthorizationManagers.not(AuthorityAuthorizationManager.hasRole(Roles.CUSTOMER))));
                })
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter))
                        .authenticationEntryPoint(problemHandlers))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(problemHandlers)
                        .accessDeniedHandler(problemHandlers));
        return http.build();
    }

    @Bean
    @ConditionalOnMissingBean
    RolesJwtAuthenticationConverter rolesJwtAuthenticationConverter(MarketWaveSecurityProperties properties) {
        return new RolesJwtAuthenticationConverter(properties.rolesClaim());
    }

    @Bean
    SecurityExceptionAdvice securityExceptionAdvice() {
        return new SecurityExceptionAdvice();
    }

    @Bean
    WebMvcConfigurer authenticatedUserResolverConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
                resolvers.add(new AuthenticatedUserArgumentResolver());
            }
        };
    }

    /** {@code "POST /api/v1/x/**"}, or a bare pattern for every method. */
    record CustomerPath(HttpMethod method, String pattern) {

        static CustomerPath parse(String entry) {
            String trimmed = entry.strip();
            int space = trimmed.indexOf(' ');
            return space < 0 ? new CustomerPath(null, trimmed)
                    : new CustomerPath(HttpMethod.valueOf(trimmed.substring(0, space)), trimmed.substring(space + 1).strip());
        }
    }

    private static java.util.Optional<String[]> toArray(List<String> paths) {
        return paths.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(paths.toArray(String[]::new));
    }
}
