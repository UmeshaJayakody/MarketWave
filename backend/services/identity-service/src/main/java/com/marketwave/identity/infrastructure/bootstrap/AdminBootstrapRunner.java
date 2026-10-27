package com.marketwave.identity.infrastructure.bootstrap;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.identity.application.BootstrapAdminService;
import com.marketwave.identity.application.IdentityProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** On startup, creates the configured administrator if it does not exist yet. */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private final BootstrapAdminService bootstrapAdmin;
    private final IdentityProperties properties;

    public AdminBootstrapRunner(BootstrapAdminService bootstrapAdmin, IdentityProperties properties) {
        this.bootstrapAdmin = bootstrapAdmin;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        IdentityProperties.BootstrapAdmin admin = properties.bootstrapAdmin();
        if (admin != null && admin.enabled()) {
            try {
                bootstrapAdmin.ensureAdmin(admin.email(), admin.password());
            } catch (BadRequestException e) {
                // Fail fast with a clear reason rather than running without an administrator.
                throw new IllegalStateException("marketwave.identity.bootstrap-admin.password is rejected: "
                        + e.getMessage(), e);
            }
        }
    }
}
