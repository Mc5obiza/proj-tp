package com.medapp.notification.controller;

import com.medapp.notification.domain.Notification;
import com.medapp.notification.domain.NotificationType;
import com.medapp.notification.service.NotificationStream;
import com.medapp.notification.store.NotificationStore;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
public class NotificationController {

    private final NotificationStore notificationStore;
    private final NotificationStream notificationStream;

    public NotificationController(NotificationStore notificationStore, NotificationStream notificationStream) {
        this.notificationStore = notificationStore;
        this.notificationStream = notificationStream;
    }

    @GetMapping("/notifications/me")
    public Flux<Notification> mine(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return notificationStore.findByRecipient(jwt.getSubject(), page, size);
    }

    @GetMapping("/notifications")
    public Flux<Notification> all(
            @RequestParam(required = false) NotificationType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return type == null
                ? notificationStore.findAll(page, size)
                : notificationStore.findByType(type, page, size);
    }

    @GetMapping(value = "/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<Notification> stream() {
        return notificationStream.asFlux();
    }
}