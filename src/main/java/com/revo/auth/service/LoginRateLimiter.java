package com.revo.auth.service;

import com.revo.auth.AuthProperties;
import com.revo.common.exception.TooManyRequestsException;
import com.revo.common.util.SlidingWindowRateLimiter;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class LoginRateLimiter {

    private final SlidingWindowRateLimiter perEmailAndIp;
    private final SlidingWindowRateLimiter perIp;

    public LoginRateLimiter(AuthProperties properties) {
        Duration window = Duration.ofMinutes(properties.loginWindowMinutes());
        this.perEmailAndIp = new SlidingWindowRateLimiter(properties.loginMaxFailuresPerEmailIp(), window);
        this.perIp = new SlidingWindowRateLimiter(properties.loginMaxFailuresPerIp(), window);
    }

    /** Call before checking the password. Blocked attempts never reach BCrypt. */
    public void checkAllowed(String email, String ip) {
        if (perEmailAndIp.isLimited(pairKey(email, ip)) || perIp.isLimited(ip)) {
            throw new TooManyRequestsException("Too many failed login attempts. Please try again later.");
        }
    }

    public void recordFailure(String email, String ip) {
        perEmailAndIp.record(pairKey(email, ip));
        perIp.record(ip);
    }

    /** Clears only this email+IP pair; the IP-wide counter is deliberately left alone. */
    public void recordSuccess(String email, String ip) {
        perEmailAndIp.reset(pairKey(email, ip));
    }

    private String pairKey(String email, String ip) {
        return email + "|" + ip;
    }
}