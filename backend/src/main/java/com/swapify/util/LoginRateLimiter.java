package com.swapify.util;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// In-memory rate limiter for login attempts.
// Limits each client IP address to at most 5 failed login attempts per 10 minutes.
// Matches the express-rate-limit configuration used in Node.js.
@Component
public class LoginRateLimiter {

    // 10 minutes in milliseconds
    private static final long WINDOW_MS = 10 * 60 * 1000L;

    // Maximum 5 failed attempts allowed in the time window
    private static final int MAX_FAILED_ATTEMPTS = 5;

    // Stores list of failed attempt timestamps per client IP
    private final Map<String, List<Long>> failedAttemptsMap = new ConcurrentHashMap<>();

    // Checks whether an IP address is currently allowed to attempt logging in.
    // Returns true if under the limit, false if rate limited.
    public synchronized boolean isAllowed(String clientIp) {
        cleanOldAttempts(clientIp);
        List<Long> attempts = failedAttemptsMap.get(clientIp);
        if (attempts == null) {
            return true;
        }
        return attempts.size() < MAX_FAILED_ATTEMPTS;
    }

    // Records a failed login attempt for the given IP address.
    public synchronized void recordFailedAttempt(String clientIp) {
        cleanOldAttempts(clientIp);
        List<Long> attempts = failedAttemptsMap.get(clientIp);
        if (attempts == null) {
            attempts = new ArrayList<>();
            failedAttemptsMap.put(clientIp, attempts);
        }
        attempts.add(System.currentTimeMillis());
    }

    // Clears failed attempts when a user successfully logs in.
    public synchronized void resetAttempts(String clientIp) {
        failedAttemptsMap.remove(clientIp);
    }

    // Helper method to remove timestamps older than 10 minutes for an IP.
    private void cleanOldAttempts(String clientIp) {
        List<Long> attempts = failedAttemptsMap.get(clientIp);
        if (attempts == null) {
            return;
        }

        long cutoffTime = System.currentTimeMillis() - WINDOW_MS;
        Iterator<Long> iterator = attempts.iterator();
        while (iterator.hasNext()) {
            Long timestamp = iterator.next();
            if (timestamp < cutoffTime) {
                iterator.remove();
            }
        }

        if (attempts.isEmpty()) {
            failedAttemptsMap.remove(clientIp);
        }
    }
}
