package com.swapify.controller;

import com.swapify.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing authentication endpoints: signup, login, logout, and current user.
// Matches routes/authRoutes.js in Node.js.
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    // Constructor injection for AuthService
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // POST /api/auth/signup - Registers a new student account
    @PostMapping("/signup")
    public ResponseEntity<Map<String, Object>> signup(
            @RequestBody Map<String, String> requestBody,
            HttpServletResponse response) {
        Map<String, Object> result = authService.signup(requestBody, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // POST /api/auth/login - Authenticates credentials and issues httpOnly cookie
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody Map<String, String> requestBody,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = authService.login(requestBody, request, response);
        return ResponseEntity.ok(result);
    }

    // POST /api/auth/logout - Clears httpOnly authentication cookie
    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletResponse response) {
        Map<String, Object> result = authService.logout(response);
        return ResponseEntity.ok(result);
    }

    // GET /api/auth/me - Returns currently logged-in user profile
    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getCurrentUser(
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = authService.getCurrentUser(request, response);
        return ResponseEntity.ok(result);
    }
}
