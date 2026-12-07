package com.medapp.notification.messaging;

import com.medapp.notification.config.RabbitConfiguration;
import com.medapp.notification.messaging.event.AppointmentCancelledEvent;
import com.medapp.notification.messaging.event.AppointmentCreatedEvent;
import com.medapp.notification.service.NotificationProcessingService;
import java.time.Duration;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

@Component
public class AppointmentEventListener {

    private final NotificationProcessingService processingService;
    private final Retry retry;

    public AppointmentEventListener(
            NotificationProcessingService processingService,
            @Value("${notification.rabbit.max-attempts:3}") long maxAttempts) {
        this.processingService = processingService;
        this.retry = Retry.backoff(Math.max(0, maxAttempts - 1), Duration.ofMillis(100))
                .maxBackoff(Duration.ofSeconds(2));
    }

    @RabbitListener(queues = RabbitConfiguration.CREATED_QUEUE)
    public Mono<Void> onAppointmentCreated(AppointmentCreatedEvent event) {
        return Mono.defer(() -> processingService.process(event)).retryWhen(retry).then();
    }

    @RabbitListener(queues = RabbitConfiguration.CANCELLED_QUEUE)
    public Mono<Void> onAppointmentCancelled(AppointmentCancelledEvent event) {
        return Mono.defer(() -> processingService.process(event)).retryWhen(retry).then();
    }
}