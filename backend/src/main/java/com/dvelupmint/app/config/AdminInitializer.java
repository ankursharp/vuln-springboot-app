package com.dvelupmint.app.config;

import com.dvelupmint.app.model.User;
import com.dvelupmint.app.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminInitializer {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private static final String ADMIN_EMAIL = "superadmin@email.com";
    private static final String ADMIN_USERNAME = "superadmin";

    @Bean
    CommandLineRunner initAdmin(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            var optionalUser = userRepository.findByEmail(ADMIN_EMAIL);

            User admin;
            if (optionalUser.isEmpty()) {
                String superAdminPassword = System.getenv("SUPERADMIN_PASSWORD");
                if (superAdminPassword == null || superAdminPassword.isBlank()) {
                    log.error("SUPERADMIN_PASSWORD environment variable must be set to initialize superadmin user.");
                    throw new IllegalStateException("Missing SUPERADMIN_PASSWORD for superadmin bootstrap");
                }

                admin = new User();
                admin.setEmail(ADMIN_EMAIL);
                admin.setUsername(ADMIN_USERNAME);
                admin.setPassword(passwordEncoder.encode(superAdminPassword));
                admin.setRole("ADMIN");
            } else {
                admin = optionalUser.get();
                if (!"ADMIN".equals(admin.getRole())) {
                    log.warn("Repairing superadmin role → was {}, setting to ADMIN", admin.getRole());
                    admin.setRole("ADMIN");
                } else {
                    log.info("Superadmin already exists with correct role");
                    return;
                }
            }

            userRepository.save(admin);
            log.warn("SUPERADMIN ENSURED → default credentials have been set and should be rotated immediately.");
        };
    }
}