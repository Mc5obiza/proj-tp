package com.medapp.notification.domain;

import java.time.Instant;
import java.util.UUID;

public record Notification(
        UUID id,
        String recipientEmail,
        NotificationType type,
        String subject,
        String message,
        NotificationStatus status,
        Instant createdAt) {
}