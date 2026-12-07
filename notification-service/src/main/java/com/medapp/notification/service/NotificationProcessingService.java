package com.medapp.notification.service;

import com.medapp.notification.domain.Notification;
import com.medapp.notification.domain.NotificationStatus;
import com.medapp.notification.domain.NotificationType;
import com.medapp.notification.messaging.event.AppointmentCancelledEvent;
import com.medapp.notification.messaging.event.AppointmentCreatedEvent;
import com.medapp.notification.store.NotificationStore;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class NotificationProcessingService {

    private static final Logger log = LoggerFactory.getLogger(NotificationProcessingService.class);

    private final NotificationStore notificationStore;
    private final NotificationMailService mailService;
    private final NotificationStream notificationStream;

    public NotificationProcessingService(
            NotificationStore notificationStore,
            NotificationMailService mailService,
            NotificationStream notificationStream) {
        this.notificationStore = notificationStore;
        this.mailService = mailService;
        this.notificationStream = notificationStream;
    }

    public Mono<Void> process(AppointmentCreatedEvent event) {
        String appointmentTime = safe(event.startTime());
        String doctorName = event.doctorName() == null || event.doctorName().isBlank()
                ? "your doctor"
                : event.doctorName();
        Mono<Notification> patientNotification = process(
                event.patientEmail(),
                NotificationType.APPOINTMENT_CREATED,
                "Appointment confirmed",
                "Your appointment with Dr. " + doctorName + " is confirmed for " + appointmentTime + ".");
        if (event.doctorEmail() == null || event.doctorEmail().isBlank()) {
            log.warn("Created appointment event {} has no doctor email; doctor notification was not sent",
                    event.appointmentId());
            return patientNotification.then();
        }
        Mono<Notification> doctorNotification = process(
                event.doctorEmail(),
                NotificationType.APPOINTMENT_CREATED,
                "New appointment booked",
                "A new appointment has been booked for " + appointmentTime
                        + ". Open your practice to view the appointment details.");
        return patientNotification.then(doctorNotification).then();
    }

    public Mono<Notification> process(AppointmentCancelledEvent event) {
        String subject = "Appointment cancelled";
        String message = "Hello " + safe(event.patientName()) + ", your appointment with "
                + safe(event.doctorName()) + " scheduled for " + safe(event.appointmentDate()) + " was cancelled.";
        return process(event.recipientEmail(), NotificationType.APPOINTMENT_CANCELLED, subject, message);
    }

    private Mono<Notification> process(String recipient, NotificationType type, String subject, String message) {
        if (recipient == null || recipient.isBlank()) {
            return Mono.error(new IllegalArgumentException("Appointment event must include a recipient email"));
        }
        return mailService.send(recipient, subject, message)
                .thenReturn(NotificationStatus.SENT)
                .onErrorResume(error -> {
                    log.error("Failed to send {} notification to {}", type, recipient, error);
                    return Mono.just(NotificationStatus.FAILED);
                })
                .flatMap(status -> notificationStore.save(new Notification(
                        UUID.randomUUID(), recipient, type, subject, message, status, Instant.now())))
                .doOnNext(notificationStream::publish);
    }

    private String safe(Object value) {
        return value == null ? "your care team" : value.toString();
    }
}