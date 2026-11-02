package com.swapify.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

// Configuration class for security components.
// We only use Spring Security's BCrypt tool to keep password hashing compatible with the Node.js backend.
@Configuration
public class SecurityConfig {

    // Creates the BCrypt password encoder bean.
    // Uses 10 salt rounds to match bcrypt in Node.js.
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}
