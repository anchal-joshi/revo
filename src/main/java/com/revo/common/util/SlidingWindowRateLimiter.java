package com.revo.common.util;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory sliding-window limiter. Fine for a single server instance.
 * With several instances, replace it with a shared store (Redis, Bucket4j).
 */
public class SlidingWindowRateLimiter {

    private static final int CLEANUP_EVERY_N_CALLS = 500;

    private final int maxRequests;
    private final Duration window;
    private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();
    private final AtomicInteger callCounter = new AtomicInteger();

    public SlidingWindowRateLimiter(int maxRequests, Duration window) {
        this.maxRequests = maxRequests;
        this.window = window;
    }

    /** Returns true and records the attempt if allowed; returns false if the limit is reached. */
    public boolean tryAcquire(String key) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(window);
        boolean[] allowed = {false};

        hits.compute(key, (k, deque) -> {
            Deque<Instant> d = (deque == null) ? new ArrayDeque<>() : deque;
            prune(d, cutoff);
            if (d.size() < maxRequests) {
                d.addLast(now);
                allowed[0] = true;
            }
            return d;
        });

        if (callCounter.incrementAndGet() % CLEANUP_EVERY_N_CALLS == 0) {
            cleanup(cutoff);
        }
        return allowed[0];
    }

    private void cleanup(Instant cutoff) {
        for (String key : hits.keySet()) {
            hits.computeIfPresent(key, (k, d) -> {
                prune(d, cutoff);
                return d.isEmpty() ? null : d;
            });
        }
    }

    private void prune(Deque<Instant> deque, Instant cutoff) {
        while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
            deque.pollFirst();
        }
    }

    /** True if the key has already used up its allowance. Does not record anything. */
    public boolean isLimited(String key) {
        Instant cutoff = Instant.now().minus(window);
        boolean[] limited = {false};
        hits.computeIfPresent(key, (k, d) -> {
            prune(d, cutoff);
            limited[0] = d.size() >= maxRequests;
            return d.isEmpty() ? null : d;
        });
        return limited[0];
    }

    /** Records one hit unconditionally. */
    public void record(String key) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(window);
        hits.compute(key, (k, d) -> {
            Deque<Instant> deque = (d == null) ? new ArrayDeque<>() : d;
            prune(deque, cutoff);
            deque.addLast(now);
            return deque;
        });
        if (callCounter.incrementAndGet() % CLEANUP_EVERY_N_CALLS == 0) {
            cleanup(cutoff);
        }
    }

    /** Forgets a key, for example after a successful login. */
    public void reset(String key) {
        hits.remove(key);
    }
}