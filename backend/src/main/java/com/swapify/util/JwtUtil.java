package com.swapify.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

// Utility class for creating and verifying JWT tokens stored in the httpOnly authentication cookie.
// Matches the jsonwebtoken npm package behavior in Node.js.
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expirationMillis;

    // Constructor injection for secret and expiration duration
    public JwtUtil(
            @Value("${swapify.jwt.secret:swapify_secure_jwt_secret_key_change_this_in_production}") String secret,
            @Value("${swapify.jwt.expiration-days:7}") int expirationDays) {
        
        // Ensure key has at least 32 bytes for HMAC-SHA256
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(keyBytes, 0, padded, 0, keyBytes.length);
            keyBytes = padded;
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMillis = (long) expirationDays * 24 * 60 * 60 * 1000L;
    }

    // Creates a new JWT token containing user id and role (valid for 7 days).
    public String createToken(Integer userId, String role) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claim("id", userId)
                .claim("role", role)
                .issuedAt(new Date(now))
                .expiration(new Date(now + this.expirationMillis))
                .signWith(this.key)
                .compact();
    }

    // Parses and validates a JWT token, returning the claims if valid.
    public Claims parseToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        try {
            return Jwts.parser()
                    .verifyWith(this.key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            return null;
        }
    }
}
