package com.flatecom.util;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory sliding-window rate limiter for OTP + sensitive endpoints.
 * In production this should be Redis-backed (see SYSTEM_DESIGN.md) so it works
 * across multiple app instances.
 */
@Component
public class RateLimiter {

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    private record Window(AtomicInteger count, long resetAt) {}

    public boolean allow(String key, int maxRequests, long windowMillis) {
        long now = System.currentTimeMillis();
        Window w = windows.compute(key, (k, existing) -> {
            if (existing == null || now > existing.resetAt()) {
                return new Window(new AtomicInteger(0), now + windowMillis);
            }
            return existing;
        });
        return w.count().incrementAndGet() <= maxRequests;
    }

    public void reset(String key) {
        windows.remove(key);
    }
}
