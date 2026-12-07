package com.medapp.notification.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medapp.notification.domain.Notification;
import com.medapp.notification.domain.NotificationStatus;
import com.medapp.notification.domain.NotificationType;
import com.medapp.notification.messaging.event.AppointmentCreatedEvent;
import com.medapp.notification.service.NotificationMailService;
import com.medapp.notification.service.NotificationProcessingService;
import com.medapp.notification.service.NotificationStream;
import com.medapp.notification.store.NotificationStore;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class AppointmentEventListenerTest {

    @Test
    void simulatedAppointmentEventIsStoredAndPublishedAsSent() {
        NotificationStore store = mock(NotificationStore.class);
        NotificationStream stream = mock(NotificationStream.class);
        NotificationMailService mailService = new NotificationMailService(
                mock(ObjectProvider.class), false);
        when(store.save(any(Notification.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        NotificationProcessingService processingService = new NotificationProcessingService(store, mailService, stream);
        AppointmentEventListener listener = new AppointmentEventListener(processingService, 3);
        AppointmentCreatedEvent event = new AppointmentCreatedEvent(
                42L, "patient@example.com", "doctor@example.com", "Lee", 7L, 10L,
                LocalDateTime.parse("2025-05-01T09:30:00"), LocalDateTime.parse("2025-05-01T10:00:00"),
                Instant.parse("2025-05-01T09:00:00Z"));

        StepVerifier.create(listener.onAppointmentCreated(event)).verifyComplete();

        org.mockito.ArgumentCaptor<Notification> captor = org.mockito.ArgumentCaptor.forClass(Notification.class);
        verify(store, times(2)).save(captor.capture());
        List<Notification> saved = captor.getAllValues();
        assertEquals("patient@example.com", saved.get(0).recipientEmail());
        assertEquals("Appointment confirmed", saved.get(0).subject());
        assertEquals("doctor@example.com", saved.get(1).recipientEmail());
        assertEquals("New appointment booked", saved.get(1).subject());
        saved.forEach(notification -> {
            assertEquals(NotificationType.APPOINTMENT_CREATED, notification.type());
            assertEquals(NotificationStatus.SENT, notification.status());
            verify(stream).publish(notification);
        });
    }

    @Test
    void mailFailureStillStoresFailedNotification() {
        NotificationStore store = mock(NotificationStore.class);
        NotificationMailService mailService = mock(NotificationMailService.class);
        NotificationStream stream = mock(NotificationStream.class);
        when(mailService.send(any(), any(), any())).thenReturn(Mono.error(new IllegalStateException("mail offline")));
        when(store.save(any(Notification.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        AppointmentEventListener listener = new AppointmentEventListener(
                new NotificationProcessingService(store, mailService, stream), 3);
        AppointmentCreatedEvent event = new AppointmentCreatedEvent(
                43L, "patient@example.com", "doctor@example.com", "Lee", 7L, 10L,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(1).plusMinutes(30), Instant.now());

        StepVerifier.create(listener.onAppointmentCreated(event)).verifyComplete();

        org.mockito.ArgumentCaptor<Notification> captor = org.mockito.ArgumentCaptor.forClass(Notification.class);
        verify(store, times(2)).save(captor.capture());
        assertEquals(List.of(NotificationStatus.FAILED, NotificationStatus.FAILED),
                captor.getAllValues().stream().map(Notification::status).toList());
    }

    @Test
    void transientStorageFailureIsRetriedWithinConfiguredLimit() {
        NotificationStore store = mock(NotificationStore.class);
        NotificationStream stream = mock(NotificationStream.class);
        NotificationMailService mailService = new NotificationMailService(mock(ObjectProvider.class), false);
        AtomicInteger attempts = new AtomicInteger();
        when(store.save(any(Notification.class))).thenAnswer(invocation -> {
            if (attempts.incrementAndGet() < 3) {
                return Mono.error(new IllegalStateException("temporary Redis outage"));
            }
            return Mono.just(invocation.getArgument(0));
        });
        AppointmentEventListener listener = new AppointmentEventListener(
                new NotificationProcessingService(store, mailService, stream), 3);
        AppointmentCreatedEvent event = new AppointmentCreatedEvent(
                44L, "patient@example.com", "doctor@example.com", "Lee", 7L, 10L,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(1).plusMinutes(30), Instant.now());

        StepVerifier.create(listener.onAppointmentCreated(event)).verifyComplete();

        assertEquals(4, attempts.get());
    }
}