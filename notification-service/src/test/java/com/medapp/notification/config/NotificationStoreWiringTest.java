package com.medapp.notification.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.medapp.notification.store.NotificationStore;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;

class NotificationStoreWiringTest {

    @Test
    void createsStoreWhenBootProvidesAnotherReactiveStringTemplate() {
        new ApplicationContextRunner()
                .withUserConfiguration(StoreWiringConfiguration.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasBean("reactiveStringRedisTemplate");
                    assertThat(context).hasBean("notificationIndexRedisTemplate");
                    assertThat(context).hasSingleBean(NotificationStore.class);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @Import({RedisConfiguration.class, NotificationStore.class})
    static class StoreWiringConfiguration {

        @Bean
        ReactiveRedisConnectionFactory connectionFactory() {
            return mock(ReactiveRedisConnectionFactory.class);
        }

        @Bean
        ReactiveStringRedisTemplate reactiveStringRedisTemplate(
                ReactiveRedisConnectionFactory connectionFactory) {
            return new ReactiveStringRedisTemplate(connectionFactory);
        }
    }
}