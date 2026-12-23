package com.campx.service;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory rate limiter for password recovery answer attempts.
 * Matches Node.js behavior: maximum 5 wrong attempts per account within a 15-minute window.
 */
@Component
public class RecoveryRateLimiter {

    public static final long WINDOW_MS = 15L * 60L * 1000L;
    public static final int MAX_ATTEMPTS = 5;

    private record AttemptWindow(long firstAttemptAtMs, int count) {}

    private final Map<String, AttemptWindow> attempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String email) {
        return currentAttempts(email) >= MAX_ATTEMPTS;
    }

    public int currentAttempts(String email) {
        AttemptWindow entry = attempts.get(email);
        if (entry == null) {
            return 0;
        }
        if (System.currentTimeMillis() - entry.firstAttemptAtMs() > WINDOW_MS) {
            attempts.remove(email, entry);
            return 0;
        }
        return entry.count();
    }

    public void recordFailure(String email) {
        long now = System.currentTimeMillis();
        attempts.compute(email, (key, existing) -> {
            if (existing == null || now - existing.firstAttemptAtMs() > WINDOW_MS) {
                return new AttemptWindow(now, 1);
            }
            return new AttemptWindow(existing.firstAttemptAtMs(), existing.count() + 1);
        });
    }

    public void clear(String email) {
        attempts.remove(email);
    }
}
