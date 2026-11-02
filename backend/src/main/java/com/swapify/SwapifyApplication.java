package com.swapify;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// Main entry point for the Swapify Spring Boot application.
// This class starts the embedded web server and initializes all Spring components.
@SpringBootApplication
public class SwapifyApplication {

    // Main method executed when running the Java application.
    public static void main(String[] args) {
        SpringApplication.run(SwapifyApplication.class, args);
    }
}
