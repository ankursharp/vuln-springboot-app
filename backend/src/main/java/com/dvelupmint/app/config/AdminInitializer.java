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

    private static final String ADMIN_EMAIL = System.getenv().getOrDefault("APP_SUPERADMIN_EMAIL", "");
    private static final String ADMIN_USERNAME = System.getenv().getOrDefault("APP_SUPERADMIN_USERNAME", "");
    private static final String ADMIN_PASSWORD = System.getenv().getOrDefault("APP_SUPERADMIN_PASSWORD", "");

    @Bean
    CommandLineRunner initAdmin(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            if (ADMIN_EMAIL == null || ADMIN_EMAIL.isBlank() ||
                ADMIN_USERNAME == null || ADMIN_USERNAME.isBlank() ||
                ADMIN_PASSWORD == null || ADMIN_PASSWORD.isBlank()) {
                log.info("Superadmin bootstrap skipped: APP_SUPERADMIN_* environment variables not fully configured");
                return;
            }

            var optionalUser = userRepository.findByEmail(ADMIN_EMAIL);

            if (optionalUser.isPresent()) {
                log.warn("Superadmin user with email {} already exists; bootstrap will not modify existing account", ADMIN_EMAIL);
                return;
            }

            log.warn("Creating bootstrap superadmin user from environment configuration...");
            User admin = new User();
            admin.setEmail(ADMIN_EMAIL);
            admin.setUsername(ADMIN_USERNAME);
            admin.setPassword(passwordEncoder.encode(ADMIN_PASSWORD));
            admin.setRole("ADMIN");

            userRepository.save(admin);
            // Avoid logging sensitive password material
            log.warn("SUPERADMIN ENSURED → account: {} (username: {})", ADMIN_EMAIL, ADMIN_USERNAME);
        };
    }
}