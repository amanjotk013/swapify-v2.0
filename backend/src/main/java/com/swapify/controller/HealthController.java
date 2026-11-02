package com.swapify.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

// Controller for server and database health verification.
// Provides the exact same /api/health endpoint as Node.js.
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    // Constructor injection for Spring JdbcTemplate.
    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Checks MySQL database connectivity and reports server status.
    @GetMapping
    public ResponseEntity<Map<String, Object>> checkHealth() {
        // Execute SELECT 1 to verify database pool health
        this.jdbcTemplate.queryForObject("SELECT 1", Integer.class);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "OK");
        response.put("message", "Swapify server and database are healthy");
        response.put("database", "connected");
        response.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(response);
    }
}
