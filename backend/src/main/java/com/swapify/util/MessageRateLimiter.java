package com.swapify.util;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// In-memory sliding window rate limiter for chat messaging.
// Limits each authenticated user to at most 20 messages per minute.
// Replicates the messageLimiter express-rate-limit configuration in Node.js.
@Component
public class MessageRateLimiter {

    // 1 minute in milliseconds
    private static final long WINDOW_MS = 60 * 1000L;

    // Maximum 20 messages allowed per minute
    private static final int MAX_MESSAGES = 20;

    // Map storing message timestamps per user
    private final Map<Integer, List<Long>> userMessageTimestamps = new ConcurrentHashMap<>();

    // Checks whether the user is allowed to send another message.
    public synchronized boolean isAllowed(int userId) {
        cleanOldTimestamps(userId);
        List<Long> timestamps = userMessageTimestamps.get(userId);
        if (timestamps == null) {
            return true;
        }
        return timestamps.size() < MAX_MESSAGES;
    }

    // Records a sent message timestamp for the user.
    public synchronized void recordMessage(int userId) {
        cleanOldTimestamps(userId);
        List<Long> timestamps = userMessageTimestamps.get(userId);
        if (timestamps == null) {
            timestamps = new ArrayList<>();
            userMessageTimestamps.put(userId, timestamps);
        }
        timestamps.add(System.currentTimeMillis());
    }

    // Cleans timestamps older than 1 minute.
    private void cleanOldTimestamps(int userId) {
        List<Long> timestamps = userMessageTimestamps.get(userId);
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
            userMessageTimestamps.remove(userId);
        }
    }
}
