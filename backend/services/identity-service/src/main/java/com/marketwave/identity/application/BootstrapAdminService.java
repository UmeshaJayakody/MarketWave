package com.marketwave.identity.application;

import com.marketwave.identity.domain.Emails;
import com.marketwave.identity.domain.PasswordPolicy;
import com.marketwave.identity.domain.Role;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.EnumSet;

/** Creates the first administrator from configuration, so a fresh environment is usable. */
@Service
public class BootstrapAdminService {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminService.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public BootstrapAdminService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    public void ensureAdmin(String email, String password) {
        String normalized = Emails.normalize(email);
        if (users.existsByEmail(normalized)) {
            return;
        }
        PasswordPolicy.check(password, normalized);
        User admin = User.register(normalized, passwordEncoder.encode(password), "Admin", "MarketWave", null,
                "LK", "Colombo", true);
        admin.replaceRoles(EnumSet.allOf(Role.class));
        admin.verifyEmail(clock.instant());
        users.save(admin);
        log.info("Created bootstrap administrator {}", normalized);
    }
}
