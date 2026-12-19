package com.revo.admin.dto;

import java.time.Instant;
import java.util.UUID;

public record RecentActivity(String type, String description, UUID referenceId, Instant occurredAt) {
}