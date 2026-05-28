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

    private static final String ADMIN_EMAIL = System.getenv().getOrDefault("APP_BOOTSTRAP_ADMIN_EMAIL", "");
    private static final String ADMIN_USERNAME = System.getenv().getOrDefault("APP_BOOTSTRAP_ADMIN_USERNAME", "");
    private static final String ADMIN_PASSWORD = System.getenv().getOrDefault("APP_BOOTSTRAP_ADMIN_PASSWORD", "");

    @Bean
    CommandLineRunner initAdmin(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            if (ADMIN_EMAIL == null || ADMIN_EMAIL.isBlank() ||
                    ADMIN_USERNAME == null || ADMIN_USERNAME.isBlank() ||
                    ADMIN_PASSWORD == null || ADMIN_PASSWORD.isBlank()) {
                log.info("Admin bootstrap skipped: APP_BOOTSTRAP_ADMIN_* not fully configured");
                return;
            }

            var optionalUser = userRepository.findByEmail(ADMIN_EMAIL);

            User admin;
            if (optionalUser.isEmpty()) {
                log.warn("Creating default admin user...");
                admin = new User();
                admin.setEmail(ADMIN_EMAIL);
                admin.setUsername(ADMIN_USERNAME);
                admin.setPassword(passwordEncoder.encode(ADMIN_PASSWORD));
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
            log.warn("SUPERADMIN ENSURED → login with email: {}", ADMIN_EMAIL);
        };
    }
}