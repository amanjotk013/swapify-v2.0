package com.swapify.util;

import com.swapify.config.CertificateConfig;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// In-memory sliding window rate limiter for public certificate verification requests.
// Strictly limits callers to at most 30 requests per minute per IP to protect against enumeration attacks.
@Component
public class VerifyRateLimiter {

    // 1-minute window in milliseconds
    private static final long WINDOW_MS = 60 * 1000L;

    private final CertificateConfig certificateConfig;
    private final Map<String, List<Long>> ipRequestTimestamps = new ConcurrentHashMap<>();

    public VerifyRateLimiter(CertificateConfig certificateConfig) {
        this.certificateConfig = certificateConfig;
    }

    // Attempts to acquire a rate limit slot for the given IP address.
    // Returns true if allowed, false if the limit (30 req/min) has been reached.
    public synchronized boolean tryAcquire(String ip) {
        if (ip == null || ip.trim().isEmpty()) {
            ip = "unknown";
        }
        cleanOldTimestamps(ip);

        List<Long> timestamps = ipRequestTimestamps.get(ip);
        int maxAllowed = certificateConfig.verifyRateLimitPerMinute;

        if (timestamps != null && timestamps.size() >= maxAllowed) {
            return false;
        }

        if (timestamps == null) {
            timestamps = new ArrayList<>();
            ipRequestTimestamps.put(ip, timestamps);
        }
        timestamps.add(System.currentTimeMillis());
        return true;
    }

    // Removes timestamps outside the current 60-second sliding window.
    private void cleanOldTimestamps(String ip) {
        List<Long> timestamps = ipRequestTimestamps.get(ip);
        if (timestamps == null) {
            return;
        }

        long cutoff = System.currentTimeMillis() - WINDOW_MS;
        Iterator<Long> iter = timestamps.iterator();
        while (iter.hasNext()) {
            Long time = iter.next();
            if (time < cutoff) {
                iter.remove();
            }
        }
        if (timestamps.isEmpty()) {
            ipRequestTimestamps.remove(ip);
        }
    }

    // Resets timestamps for a given IP address (useful for automated testing)
    public synchronized void resetIp(String ip) {
        if (ip != null) {
            ipRequestTimestamps.remove(ip);
        }
    }
}
