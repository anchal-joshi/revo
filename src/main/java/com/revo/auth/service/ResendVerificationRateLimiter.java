package com.revo.auth.service;

import com.revo.auth.AuthProperties;
import com.revo.common.exception.TooManyRequestsException;
import com.revo.common.util.SlidingWindowRateLimiter;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class ResendVerificationRateLimiter {

    private final SlidingWindowRateLimiter perEmail;
    private final SlidingWindowRateLimiter perIp;

    public ResendVerificationRateLimiter(AuthProperties properties) {
        Duration window = Duration.ofMinutes(properties.resendWindowMinutes());
        this.perEmail = new SlidingWindowRateLimiter(properties.resendMaxPerEmail(), window);
        this.perIp = new SlidingWindowRateLimiter(properties.resendMaxPerIp(), window);
    }

    public void check(String email, String clientIp) {
        boolean emailOk = perEmail.tryAcquire(email);
        boolean ipOk = perIp.tryAcquire(clientIp);
        if (!emailOk || !ipOk) {
            throw new TooManyRequestsException("Too many requests. Please try again later.");
        }
    }
}