package com.swapify.runner;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

// Command line runner that automatically checks for an administrator account on application startup.
// If no administrator exists, it creates the initial platform admin record safely.
// Matches the purpose of scripts/createAdmin.js.
@Component
public class CreateAdminRunner implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder;

    // Injects JdbcTemplate for plain SQL and BCrypt for password hashing.
    public CreateAdminRunner(JdbcTemplate jdbcTemplate, BCryptPasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    // Runs once when the Spring Boot application finishes starting.
    @Override
    public void run(String... args) {
        try {
            // Check if at least one administrator account already exists
            String countSql = "SELECT COUNT(*) FROM users WHERE role = 'admin'";
            Integer adminCount = this.jdbcTemplate.queryForObject(countSql, Integer.class);

            if (adminCount != null && adminCount > 0) {
                System.out.println("✅ Administrator account check: " + adminCount + " admin account(s) present.");
                return;
            }

            // Create default initial administrator
            String defaultName = "Platform Admin";
            String defaultEmail = "admin@swapify.com";
            String defaultPassword = "adminpassword";

            // Hash password securely with BCrypt
            String passwordHash = this.passwordEncoder.encode(defaultPassword);

            String insertSql = "INSERT INTO users (name, email, password_hash, role, status) VALUES (?, ?, ?, 'admin', 'active')";
            this.jdbcTemplate.update(insertSql, defaultName, defaultEmail, passwordHash);

            System.out.println("==================================================");
            System.out.println("🎉 Initial Swapify Admin Account Created Successfully!");
            System.out.println("   Email:    " + defaultEmail);
            System.out.println("   Password: " + defaultPassword);
            System.out.println("   Role:     admin");
            System.out.println("==================================================");

        } catch (Exception e) {
            System.err.println("⚠️ Warning during admin runner execution: " + e.getMessage());
        }
    }
}
