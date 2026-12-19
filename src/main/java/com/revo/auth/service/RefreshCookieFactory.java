package com.revo.auth.service;

import com.revo.auth.AuthProperties;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RefreshCookieFactory {

    private static final String COOKIE_PATH = "/api/v1/auth";

    private final AuthProperties properties;

    public RefreshCookieFactory(AuthProperties properties) {
        this.properties = properties;
    }

    public ResponseCookie create(String rawToken) {
        return build(rawToken, Duration.ofDays(properties.refreshTokenExpirationDays()));
    }

    /** Used by logout: an empty cookie that expires immediately. */
    public ResponseCookie clear() {
        return build("", Duration.ZERO);
    }

    public String cookieName() {
        return properties.refreshCookieName();
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(properties.refreshCookieName(), value)
                .httpOnly(true)
                .secure(properties.refreshCookieSecure())
                .sameSite(properties.refreshCookieSameSite())
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}