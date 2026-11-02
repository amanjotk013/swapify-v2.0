package com.swapify.util;

import com.swapify.exception.CustomApiException;
import com.swapify.model.User;
import com.swapify.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

// Helper class for user authentication, cookie management, and authorization checks.
// Replicates the behavior of middleware/auth.js in Node.js.
@Component
public class AuthHelper {

    private static final String COOKIE_NAME = "token";
    private static final long SEVEN_DAYS_SECONDS = 7 * 24 * 60 * 60L;

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    // Constructor injection for JwtUtil and UserRepository
    public AuthHelper(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    // Extracts the JWT token from the HTTP request cookies.
    public String extractToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    // Sets the JWT token inside an httpOnly cookie with 7 days expiration.
    public void setTokenCookie(HttpServletResponse response, String token) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, token)
                .httpOnly(true)
                .path("/")
                .maxAge(SEVEN_DAYS_SECONDS)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    // Clears the JWT cookie by setting maxAge to 0.
    public void clearTokenCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, "")
                .httpOnly(true)
                .path("/")
                .maxAge(0)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    // Verifies that a valid user is logged in. Throws CustomApiException if not.
    // Matches requireLogin middleware in Node.js.
    public User requireLogin(HttpServletRequest request, HttpServletResponse response) {
        String token = extractToken(request);
        if (token == null || token.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.UNAUTHORIZED, "Authentication required. Please log in.");
        }

        Claims claims;
        try {
            claims = jwtUtil.parseToken(token);
        } catch (Exception ex) {
            clearTokenCookie(response);
            throw new CustomApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired session. Please log in again.");
        }

        Integer userId = claims.get("id", Integer.class);
        if (userId == null) {
            clearTokenCookie(response);
            throw new CustomApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired session. Please log in again.");
        }

        User user = userRepository.findById(userId);
        if (user == null) {
            clearTokenCookie(response);
            throw new CustomApiException(HttpStatus.UNAUTHORIZED, "Account no longer exists. Please sign up or log in again.");
        }

        if ("suspended".equalsIgnoreCase(user.getStatus())) {
            clearTokenCookie(response);
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Your account has been suspended. Please contact platform administrators.");
        }

        return user;
    }

    // Verifies that the logged-in user is an administrator.
    // Matches requireAdmin middleware in Node.js.
    public User requireAdmin(HttpServletRequest request, HttpServletResponse response) {
        User user = requireLogin(request, response);
        if (!"admin".equalsIgnoreCase(user.getRole())) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Access denied: Administrator privileges required.");
        }
        return user;
    }

    // Optionally retrieves the current user if a valid token is present; returns null otherwise.
    // Matches optionalAuth middleware in Node.js.
    public User getOptionalUser(HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null || token.trim().isEmpty()) {
            return null;
        }

        try {
            Claims claims = jwtUtil.parseToken(token);
            Integer userId = claims.get("id", Integer.class);
            if (userId != null) {
                User user = userRepository.findById(userId);
                if (user != null && !"suspended".equalsIgnoreCase(user.getStatus())) {
                    return user;
                }
            }
        } catch (Exception ignored) {
            // Token is invalid or expired; proceed unauthenticated
        }

        return null;
    }
}
