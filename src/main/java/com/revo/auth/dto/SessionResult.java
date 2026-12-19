package com.revo.auth.dto;

/** Internal: the refresh token goes into the cookie, never into the JSON body. */
public record SessionResult(AuthResponse response, String rawRefreshToken) {
}