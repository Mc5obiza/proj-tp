package com.medapp.notification.messaging.event;

import java.time.Instant;
import java.time.LocalDateTime;

public record AppointmentCreatedEvent(
        Long appointmentId,
        String patientEmail,
        String doctorEmail,
        String doctorName,
        Long doctorId,
        Long slotId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Instant createdAt) {
}