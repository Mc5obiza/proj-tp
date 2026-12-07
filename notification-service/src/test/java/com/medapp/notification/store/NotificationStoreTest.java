package com.medapp.notification.store;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medapp.notification.domain.Notification;
import com.medapp.notification.domain.NotificationStatus;
import com.medapp.notification.domain.NotificationType;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.data.redis.core.ReactiveZSetOperations;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class NotificationStoreTest {

    private final ReactiveRedisTemplate<String, Notification> notificationRedis = org.mockito.Mockito.mock(ReactiveRedisTemplate.class);
    private final ReactiveStringRedisTemplate indexRedis = org.mockito.Mockito.mock(ReactiveStringRedisTemplate.class);
    private final ReactiveValueOperations<String, Notification> notificationValues = org.mockito.Mockito.mock(ReactiveValueOperations.class);
    private final ReactiveValueOperations<String, String> indexValues = org.mockito.Mockito.mock(ReactiveValueOperations.class);
    private final ReactiveZSetOperations<String, String> sortedSets = org.mockito.Mockito.mock(ReactiveZSetOperations.class);
    private final NotificationStore store = new NotificationStore(notificationRedis, indexRedis, 30);

    @BeforeEach
    void setUp() {
        when(notificationRedis.opsForValue()).thenReturn(notificationValues);
        when(indexRedis.opsForValue()).thenReturn(indexValues);
        when(indexRedis.opsForZSet()).thenReturn(sortedSets);
    }

    @Test
    void saveWritesValueAndAllThreeIndexes() {
        Notification notification = notification();
        when(notificationValues.set(anyString(), any(Notification.class), any(Duration.class))).thenReturn(Mono.just(true));
        when(indexValues.set(anyString(), anyString())).thenReturn(Mono.just(true));
        when(sortedSets.add(anyString(), anyString(), any(Double.class))).thenReturn(Mono.just(true));

        StepVerifier.create(store.save(notification))
                .expectNext(notification)
                .verifyComplete();

        verify(notificationValues).set(eq("notification:" + notification.id()), eq(notification), eq(Duration.ofDays(30)));
        verify(indexValues).set("notification:indexes:" + notification.id(),
                "notifications:all\nnotifications:user:patient@example.com\nnotifications:type:APPOINTMENT_CREATED");
        verify(sortedSets).add("notifications:all", notification.id().toString(), notification.createdAt().toEpochMilli());
        verify(sortedSets).add("notifications:user:patient@example.com", notification.id().toString(), notification.createdAt().toEpochMilli());
        verify(sortedSets).add("notifications:type:APPOINTMENT_CREATED", notification.id().toString(), notification.createdAt().toEpochMilli());
    }

    @Test
    void indexesRecipientEmailWithoutCaseOrWhitespaceDifferences() {
        Notification notification = new Notification(UUID.randomUUID(), " Doctor@Example.com ",
                NotificationType.APPOINTMENT_CREATED, "New appointment booked", "A new appointment was booked",
                NotificationStatus.SENT, Instant.parse("2025-01-01T10:00:00Z"));
        when(notificationValues.set(anyString(), any(Notification.class), any(Duration.class))).thenReturn(Mono.just(true));
        when(indexValues.set(anyString(), anyString())).thenReturn(Mono.just(true));
        when(sortedSets.add(anyString(), anyString(), any(Double.class))).thenReturn(Mono.just(true));

        StepVerifier.create(store.save(notification))
                .expectNext(notification)
                .verifyComplete();

        verify(indexValues).set("notification:indexes:" + notification.id(),
                "notifications:all\nnotifications:user:doctor@example.com\nnotifications:type:APPOINTMENT_CREATED");
    }

    @Test
    void findAllReadsNewestPageFromIndex() {
        Notification notification = notification();
        String id = notification.id().toString();
        when(sortedSets.reverseRange("notifications:all", Range.closed(0L, -1L))).thenReturn(Flux.just(id));
        when(notificationValues.multiGet(List.of("notification:" + id))).thenReturn(Mono.just(List.of(notification)));

        StepVerifier.create(store.findAll(0, 10))
                .expectNext(notification)
                .verifyComplete();
    }

    @Test
    void expiredRecordIsSkippedAndRemovedFromEveryRecordedIndex() {
        String id = UUID.randomUUID().toString();
        String metadataKey = "notification:indexes:" + id;
        when(sortedSets.reverseRange("notifications:all", Range.closed(0L, -1L))).thenReturn(Flux.just(id));
        when(notificationValues.multiGet(List.of("notification:" + id)))
                .thenReturn(Mono.just(Collections.singletonList(null)));
        when(indexValues.get(metadataKey)).thenReturn(Mono.just(
                "notifications:all\nnotifications:user:patient@example.com\nnotifications:type:APPOINTMENT_CREATED"));
        when(sortedSets.remove(anyString(), eq(id))).thenReturn(Mono.just(1L));
        when(indexRedis.delete(metadataKey)).thenReturn(Mono.just(1L));

        StepVerifier.create(store.findAll(0, 10))
                .verifyComplete();

        verify(sortedSets).remove("notifications:all", id);
        verify(sortedSets).remove("notifications:user:patient@example.com", id);
        verify(sortedSets).remove("notifications:type:APPOINTMENT_CREATED", id);
    }

    private Notification notification() {
        return new Notification(UUID.randomUUID(), "patient@example.com", NotificationType.APPOINTMENT_CREATED,
                "Appointment confirmed", "Your appointment is confirmed", NotificationStatus.SENT,
                Instant.parse("2025-01-01T10:00:00Z"));
    }
}