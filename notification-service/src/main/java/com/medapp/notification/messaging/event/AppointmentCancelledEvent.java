package com.medapp.notification.messaging.event;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.Instant;

public record AppointmentCancelledEvent(
        String appointmentId,
        @JsonAlias("patientEmail") String recipientEmail,
        String patientName,
        String doctorName,
        @JsonAlias({"scheduledAt", "appointmentDateTime"}) Instant appointmentDate) {
}