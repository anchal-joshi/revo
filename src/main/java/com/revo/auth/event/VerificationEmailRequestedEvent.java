package com.revo.auth.event;

public record VerificationEmailRequestedEvent(String email, String fullName, String rawToken, long validForHours) {
}