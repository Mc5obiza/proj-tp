package com.medapp.notification.config;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfiguration {

    public static final String APPOINTMENT_EXCHANGE = "appointment.exchange";
    public static final String CREATED_QUEUE = "notification.appointment.created";
    public static final String CANCELLED_QUEUE = "notification.appointment.cancelled";

    @Bean
    TopicExchange appointmentExchange() {
        return new TopicExchange(APPOINTMENT_EXCHANGE, true, false);
    }

    @Bean
    Queue createdQueue() {
        return QueueBuilder.durable(CREATED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(CREATED_QUEUE + ".dlq")
                .build();
    }

    @Bean
    Queue cancelledQueue() {
        return QueueBuilder.durable(CANCELLED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(CANCELLED_QUEUE + ".dlq")
                .build();
    }

    @Bean
    Queue createdDeadLetterQueue() {
        return QueueBuilder.durable(CREATED_QUEUE + ".dlq").build();
    }

    @Bean
    Queue cancelledDeadLetterQueue() {
        return QueueBuilder.durable(CANCELLED_QUEUE + ".dlq").build();
    }

    @Bean
    Binding createdBinding(Queue createdQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(createdQueue).to(appointmentExchange).with("appointment.created");
    }

    @Bean
    Binding cancelledBinding(Queue cancelledQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(cancelledQueue).to(appointmentExchange).with("appointment.cancelled");
    }

    @Bean
    Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            Jackson2JsonMessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}