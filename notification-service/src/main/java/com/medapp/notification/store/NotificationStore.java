package com.medapp.notification.store;

import com.medapp.notification.domain.Notification;
import com.medapp.notification.domain.NotificationType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public class NotificationStore {

    private static final String ALL_INDEX = "notifications:all";
    private static final String USER_INDEX_PREFIX = "notifications:user:";
    private static final String TYPE_INDEX_PREFIX = "notifications:type:";
    private static final String RECORD_PREFIX = "notification:";
    private static final String INDEX_METADATA_PREFIX = "notification:indexes:";

    private final ReactiveRedisTemplate<String, Notification> notificationRedis;
    private final ReactiveStringRedisTemplate indexRedis;
    private final Duration ttl;

    public NotificationStore(
            ReactiveRedisTemplate<String, Notification> notificationRedis,
            @Qualifier("notificationIndexRedisTemplate") ReactiveStringRedisTemplate indexRedis,
            @org.springframework.beans.factory.annotation.Value("${notification.ttl-days:30}") long ttlDays) {
        this.notificationRedis = notificationRedis;
        this.indexRedis = indexRedis;
        this.ttl = Duration.ofDays(ttlDays);
    }

    public Mono<Notification> save(Notification notification) {
        String id = notification.id().toString();
        List<String> indexKeys = indexKeys(notification);
        double score = notification.createdAt().toEpochMilli();
        return Mono.when(
                        notificationRedis.opsForValue().set(recordKey(id), notification, ttl),
                        indexRedis.opsForValue().set(metadataKey(id), String.join("\n", indexKeys)),
                        indexRedis.opsForZSet().add(ALL_INDEX, id, score),
                        indexRedis.opsForZSet().add(userIndex(notification.recipientEmail()), id, score),
                        indexRedis.opsForZSet().add(typeIndex(notification.type()), id, score))
                .thenReturn(notification);
    }

    public Flux<Notification> findByRecipient(String email, int page, int size) {
        return find(userIndex(email), page, size);
    }

    public Flux<Notification> findAll(int page, int size) {
        return find(ALL_INDEX, page, size);
    }

    public Flux<Notification> findByType(NotificationType type, int page, int size) {
        return find(typeIndex(type), page, size);
    }

    private Flux<Notification> find(String index, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            return Flux.error(new IllegalArgumentException("page must be non-negative and size must be between 1 and 100"));
        }
        return indexRedis.opsForZSet().reverseRange(index, Range.closed(0L, -1L))
                .collectList()
                .flatMap(ids -> {
                    if (ids.isEmpty()) {
                        return Mono.just(List.<Notification>of());
                    }
                    List<String> keys = ids.stream().map(this::recordKey).toList();
                    return notificationRedis.opsForValue().multiGet(keys)
                            .flatMap(values -> materialize(index, ids, values));
                })
                .flatMapMany(notifications -> Flux.fromIterable(notifications)
                        .skip((long) page * size)
                        .take(size));
    }

    private Mono<List<Notification>> materialize(String queriedIndex, List<String> ids, List<Notification> values) {
        List<Notification> notifications = new ArrayList<>();
        List<String> expiredIds = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            Notification notification = i < values.size() ? values.get(i) : null;
            if (notification == null) {
                expiredIds.add(ids.get(i));
            } else {
                notifications.add(notification);
            }
        }
        return Flux.fromIterable(expiredIds)
                .flatMap(id -> removeExpiredId(queriedIndex, id))
                .then(Mono.just(notifications));
    }

    private Mono<Void> removeExpiredId(String queriedIndex, String id) {
        return indexRedis.opsForValue().get(metadataKey(id))
                .flatMap(indexKeys -> Flux.fromArray(indexKeys.split("\n"))
                        .filter(key -> !key.isBlank())
                        .flatMap(key -> indexRedis.opsForZSet().remove(key, id))
                        .then(indexRedis.delete(metadataKey(id)))
                        .thenReturn(true))
                .defaultIfEmpty(false)
                .flatMap(metadataFound -> metadataFound
                        ? Mono.empty()
                        : indexRedis.opsForZSet().remove(queriedIndex, id).then());
    }

    private List<String> indexKeys(Notification notification) {
        return List.of(ALL_INDEX, userIndex(notification.recipientEmail()), typeIndex(notification.type()));
    }

    private String recordKey(String id) {
        return RECORD_PREFIX + id;
    }

    private String metadataKey(String id) {
        return INDEX_METADATA_PREFIX + id;
    }

    private String userIndex(String email) {
        return USER_INDEX_PREFIX + email.trim().toLowerCase(Locale.ROOT);
    }

    private String typeIndex(NotificationType type) {
        return TYPE_INDEX_PREFIX + Objects.requireNonNull(type).name();
    }
}