package com.medapp.notification.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medapp.notification.config.SecurityConfiguration;
import com.medapp.notification.domain.Notification;
import com.medapp.notification.domain.NotificationStatus;
import com.medapp.notification.domain.NotificationType;
import com.medapp.notification.exception.GlobalExceptionHandler;
import com.medapp.notification.service.NotificationStream;
import com.medapp.notification.store.NotificationStore;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

@WebFluxTest(NotificationController.class)
@Import({SecurityConfiguration.class, GlobalExceptionHandler.class})
class NotificationControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private NotificationStore notificationStore;

    @MockBean
    private NotificationStream notificationStream;

    @MockBean
    private ReactiveJwtDecoder jwtDecoder;

    @Test
    void patientCanReadOnlyTheirOwnNotifications() {
        Notification notification = notification();
        when(notificationStore.findByRecipient("patient@example.com", 0, 10)).thenReturn(Flux.just(notification));

        webTestClient.mutateWith(mockJwt().jwt(jwt -> jwt.subject("patient@example.com").claim("role", "PATIENT")))
                .get()
                .uri("/notifications/me?page=0&size=10")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Notification.class).hasSize(1);

        verify(notificationStore).findByRecipient("patient@example.com", 0, 10);
    }

    @Test
    void adminCanFilterNotificationsByType() {
        Notification notification = notification();
        when(notificationStore.findByType(NotificationType.APPOINTMENT_CREATED, 1, 5)).thenReturn(Flux.just(notification));

        webTestClient.mutateWith(mockJwt()
                        .jwt(jwt -> jwt.subject("admin@example.com").claim("role", "ADMIN"))
                        .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .get()
                .uri("/notifications?type=APPOINTMENT_CREATED&page=1&size=5")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Notification.class).hasSize(1);

        verify(notificationStore).findByType(NotificationType.APPOINTMENT_CREATED, 1, 5);
    }

    @Test
    void patientCannotReadAdministrativeList() {
        webTestClient.mutateWith(mockJwt().jwt(jwt -> jwt.subject("patient@example.com").claim("role", "PATIENT")))
                .get()
                .uri("/notifications")
                .exchange()
                .expectStatus().isForbidden();
    }

    private Notification notification() {
        return new Notification(UUID.randomUUID(), "patient@example.com", NotificationType.APPOINTMENT_CREATED,
                "Appointment confirmed", "Your appointment is confirmed", NotificationStatus.SENT, Instant.now());
    }
}