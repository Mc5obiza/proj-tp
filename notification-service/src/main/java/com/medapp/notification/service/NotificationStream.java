package com.medapp.notification.service;

import com.medapp.notification.domain.Notification;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class NotificationStream {

    private final Sinks.Many<Notification> sink = Sinks.many().multicast().onBackpressureBuffer();

    public void publish(Notification notification) {
        sink.tryEmitNext(notification);
    }

    public Flux<Notification> asFlux() {
        return sink.asFlux();
    }
}