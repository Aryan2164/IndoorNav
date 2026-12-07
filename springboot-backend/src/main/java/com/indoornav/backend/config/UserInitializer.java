package com.indoornav.backend.config;

import com.indoornav.backend.entity.User;
import com.indoornav.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Ensures configured ADMIN, SURVEYOR, and USER accounts exist in the database
 * using BCrypt password hashes and externalized environment variables.
 */
@Component
@Order(1)
public class UserInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(UserInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:admin}")
    private String adminUsername;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Value("${app.surveyor.username:surveyor}")
    private String surveyorUsername;

    @Value("${app.surveyor.password:}")
    private String surveyorPassword;

    @Value("${INDOORNAV_USER_PASSWORD:}")
    private String userPassword;

    public UserInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedIfMissing(adminUsername, adminPassword, "System Administrator", "ROLE_ADMIN");
        seedIfMissing(surveyorUsername, surveyorPassword, "Wi-Fi Site Surveyor", "ROLE_SURVEYOR");
        seedIfMissing("user", userPassword, "Standard Navigator", "ROLE_USER");
    }

    private void seedIfMissing(String username, String rawPassword, String fullName, String role) {
        if (!rawPassword.isBlank() && userRepository.findByUsername(username).isEmpty()) {
            User u = new User(username, passwordEncoder.encode(rawPassword), fullName, role);
            u.setEnabled(true);
            userRepository.save(u);
            log.info("Initialized default {} account: '{}'", role, username);
        }
    }
}
