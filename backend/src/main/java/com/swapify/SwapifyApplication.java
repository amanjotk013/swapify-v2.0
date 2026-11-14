package com.swapify;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

// Main entry point for the Swapify Spring Boot application.
// This class starts the embedded web server and initializes all Spring components and background jobs.
@SpringBootApplication
@EnableScheduling
public class SwapifyApplication {

    // Main method executed when running the Java application.
    public static void main(String[] args) {
        loadDotEnv();
        SpringApplication.run(SwapifyApplication.class, args);
    }

    // Automatically loads environment variables from .env files if present
    private static void loadDotEnv() {
        String[] possiblePaths = { ".env", "backend/.env", "../.env", "../backend/.env" };
        for (String path : possiblePaths) {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                try {
                    List<String> lines = Files.readAllLines(f.toPath());
                    for (String line : lines) {
                        String trimmed = line.trim();
                        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                        int eq = trimmed.indexOf('=');
                        if (eq > 0) {
                            String key = trimmed.substring(0, eq).trim();
                            String val = trimmed.substring(eq + 1).trim();
                            if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                                val = val.substring(1, val.length() - 1);
                            }
                            if (System.getProperty(key) == null && System.getenv(key) == null) {
                                System.setProperty(key, val);
                            }
                        }
                    }
                    System.out.println("🌱 Loaded environment configuration from: " + f.getAbsolutePath());
                    break;
                } catch (Exception e) {
                    System.err.println("Could not load .env from " + path + ": " + e.getMessage());
                }
            }
        }
    }
}
