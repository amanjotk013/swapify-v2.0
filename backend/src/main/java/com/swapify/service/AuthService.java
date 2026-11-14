package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.Completeness;
import com.swapify.model.User;
import com.swapify.repository.UserRepository;
import com.swapify.util.AuthHelper;
import com.swapify.util.JwtUtil;
import com.swapify.util.LoginRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// Service containing all authentication and session business logic.
// Matches the functionality of controllers/authController.js in Node.js.
@Service
public class AuthService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthHelper authHelper;
    private final LoginRateLimiter loginRateLimiter;
    private final CreditService creditService;

    // Constructor injection for all required dependencies
    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            AuthHelper authHelper,
            LoginRateLimiter loginRateLimiter,
            CreditService creditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.authHelper = authHelper;
        this.loginRateLimiter = loginRateLimiter;
        this.creditService = creditService;
    }

    // Handles user registration with validation, password hashing, and cookie creation.
    public Map<String, Object> signup(Map<String, String> requestBody, HttpServletResponse response) {
        String name = requestBody.get("name") != null ? requestBody.get("name").trim() : "";
        String email = requestBody.get("email") != null ? requestBody.get("email").trim().toLowerCase() : "";
        String password = requestBody.get("password") != null ? requestBody.get("password") : "";
        String confirmPassword = requestBody.get("confirmPassword") != null ? requestBody.get("confirmPassword") : "";
        String college = requestBody.get("college") != null ? requestBody.get("college").trim() : null;
        String city = requestBody.get("city") != null ? requestBody.get("city").trim() : null;

        // Validate full name
        if (name.length() < 2) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Full name is required (minimum 2 characters).");
        }

        // Validate email format
        if (email.isEmpty() || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please provide a valid email address.");
        }

        // Validate password strength
        if (password.isEmpty() || !PASSWORD_PATTERN.matcher(password).matches()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Password must be at least 8 characters long and contain at least 1 letter and 1 number.");
        }

        // Confirm passwords match
        if (!password.equals(confirmPassword)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
        }

        // Check if an account already exists with this email
        User existing = userRepository.findByEmail(email);
        if (existing != null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "An account with this email already exists.");
        }

        // Hash the password using BCrypt with 10 salt rounds
        String passwordHash = passwordEncoder.encode(password);

        // Insert new user into the database
        int newUserId = userRepository.create(name, email, passwordHash, college, city);

        // Grant starting signup credits (5 credits)
        creditService.grantSignupBonus(newUserId);

        // Generate JWT token and set in httpOnly cookie
        String token = jwtUtil.createToken(newUserId, "user");
        authHelper.setTokenCookie(response, token);

        // Build the safe user payload (excluding passwordHash)
        User userPayload = new User();
        userPayload.setId(newUserId);
        userPayload.setName(name);
        userPayload.setEmail(email);
        userPayload.setRole("user");
        userPayload.setCollege(college);
        userPayload.setCity(city);
        userPayload.setPhotoUrl(null);
        userPayload.setBio(null);
        userPayload.setAvailability(null);
        userPayload.setMeetingMode("both");
        userPayload.setStatus("active");

        Completeness completeness = calculateCompleteness(userPayload);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Account created successfully! Welcome to Swapify.");
        result.put("user", userPayload);
        result.put("completeness", completeness);
        return result;
    }

    // Handles user login with rate limiting, credentials verification, and cookie creation.
    public Map<String, Object> login(Map<String, String> requestBody, HttpServletRequest request, HttpServletResponse response) {
        String clientIp = getClientIp(request);

        // Check rate limiter: maximum 5 failed attempts per 10 minutes per IP
        if (!loginRateLimiter.isAllowed(clientIp)) {
            throw new CustomApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed login attempts. Please wait 10 minutes before trying again.");
        }

        String email = requestBody.get("email") != null ? requestBody.get("email").trim().toLowerCase() : "";
        String password = requestBody.get("password") != null ? requestBody.get("password") : "";

        // Validate required fields
        if (email.isEmpty() || password.isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please enter both email and password.");
        }

        String invalidCredentialsMessage = "Email or password is wrong";

        // Find user by email
        User user = userRepository.findByEmail(email);
        if (user == null) {
            loginRateLimiter.recordFailedAttempt(clientIp);
            throw new CustomApiException(HttpStatus.UNAUTHORIZED, invalidCredentialsMessage);
        }

        // Check account suspension status
        if ("suspended".equalsIgnoreCase(user.getStatus())) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Your account has been suspended. Please contact platform administrators.");
        }

        // Compare password against BCrypt hash
        boolean passwordMatches = passwordEncoder.matches(password, user.getPasswordHash());
        if (!passwordMatches) {
            loginRateLimiter.recordFailedAttempt(clientIp);
            throw new CustomApiException(HttpStatus.UNAUTHORIZED, invalidCredentialsMessage);
        }

        // Reset failed login attempts on successful login
        loginRateLimiter.resetAttempts(clientIp);

        // Generate JWT token and set in httpOnly cookie
        String token = jwtUtil.createToken(user.getId(), user.getRole());
        authHelper.setTokenCookie(response, token);

        // Build the safe user payload
        User userPayload = new User();
        userPayload.setId(user.getId());
        userPayload.setName(user.getName());
        userPayload.setEmail(user.getEmail());
        userPayload.setRole(user.getRole());
        userPayload.setCollege(user.getCollege());
        userPayload.setCity(user.getCity());
        userPayload.setBio(user.getBio());
        userPayload.setPhotoUrl(user.getPhotoUrl());
        userPayload.setAvailability(user.getAvailability());
        userPayload.setMeetingMode(user.getMeetingMode());
        userPayload.setStatus(user.getStatus());

        Completeness completeness = calculateCompleteness(userPayload);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Logged in successfully.");
        result.put("user", userPayload);
        result.put("completeness", completeness);
        return result;
    }

    // Handles user logout by clearing the authentication cookie.
    public Map<String, Object> logout(HttpServletResponse response) {
        authHelper.clearTokenCookie(response);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Logged out successfully.");
        return result;
    }

    // Retrieves the currently logged-in user's profile and completeness.
    public Map<String, Object> getCurrentUser(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Completeness completeness = calculateCompleteness(user);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("user", user);
        result.put("completeness", completeness);
        return result;
    }

    // Calculates profile completeness score (+20% for photo, bio, college, city, availability).
    public static Completeness calculateCompleteness(User user) {
        int score = 0;
        List<String> missingSteps = new ArrayList<>();

        if (user.getPhotoUrl() != null && !user.getPhotoUrl().trim().isEmpty()) {
            score += 20;
        } else {
            missingSteps.add("Upload a profile photo (+20%)");
        }

        if (user.getBio() != null && !user.getBio().trim().isEmpty()) {
            score += 20;
        } else {
            missingSteps.add("Add a short bio (+20%)");
        }

        if (user.getCollege() != null && !user.getCollege().trim().isEmpty()) {
            score += 20;
        } else {
            missingSteps.add("Add your college name (+20%)");
        }

        if (user.getCity() != null && !user.getCity().trim().isEmpty()) {
            score += 20;
        } else {
            missingSteps.add("Add your city (+20%)");
        }

        if (user.getAvailability() != null && !user.getAvailability().trim().isEmpty()) {
            score += 20;
        } else {
            missingSteps.add("Add your weekly availability (+20%)");
        }

        int percentage = Math.min(score, 100);
        String hint = "Your profile is 100% complete! Perfect for finding swap partners.";
        if (!missingSteps.isEmpty()) {
            hint = "Next step: " + missingSteps.get(0);
        }

        return new Completeness(percentage, hint, missingSteps);
    }

    // Helper method to retrieve client IP from request headers or remote address.
    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.trim().isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
