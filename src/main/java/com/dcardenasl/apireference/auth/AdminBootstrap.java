package com.dcardenasl.apireference.auth;

import com.dcardenasl.apireference.common.AppProperties;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import com.dcardenasl.apireference.user.UserRepository;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** With no users at startup, creates the first admin from ADMIN_EMAIL and ADMIN_PASSWORD; never touches an existing user. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final Clock clock;

    public AdminBootstrap(
            UserRepository users, PasswordEncoder passwordEncoder, AppProperties properties, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        if (properties.adminEmail().isBlank() || properties.adminPassword().isBlank()) {
            log.warn("There are no users and ADMIN_EMAIL or ADMIN_PASSWORD is not set: no admin was created.");
            return;
        }
        User admin = new User(
                properties.adminEmail().trim(),
                "Admin",
                passwordEncoder.encode(properties.adminPassword()),
                Role.ADMIN,
                clock.instant());
        try {
            users.saveAndFlush(admin);
            log.info("Created the initial admin.");
        } catch (DataIntegrityViolationException alreadyThere) {
            log.info("The initial admin already exists; nothing was changed.");
        }
    }
}
