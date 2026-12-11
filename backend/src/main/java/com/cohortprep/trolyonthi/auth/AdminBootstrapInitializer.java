package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.users.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapInitializer.class);

    private final AdminBootstrapProperties properties;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapInitializer(
            AdminBootstrapProperties properties,
            UserService userService,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            return;
        }

        if (!StringUtils.hasText(properties.getEmail()) || !StringUtils.hasText(properties.getPassword())) {
            log.warn("Admin bootstrap is enabled, but email or password is missing. Skipping admin creation.");
            return;
        }

        String normalizedEmail = UserService.normalizeEmail(properties.getEmail());
        String passwordHash = passwordEncoder.encode(properties.getPassword());
        boolean created = userService.ensureBootstrapAdmin(
                normalizedEmail,
                properties.getDisplayName(),
                passwordHash
        );

        if (created) {
            log.info("Initialized development admin account: {}", normalizedEmail);
        } else {
            log.info("Development admin account already exists, reusing existing record: {}", normalizedEmail);
        }
    }
}
