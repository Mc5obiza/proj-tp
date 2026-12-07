package com.medapp.appointment.messaging;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

import com.medapp.appointment.domain.Appointment;
import com.medapp.appointment.dto.DoctorProfileResponse;
import com.medapp.appointment.event.AppointmentCancelledEvent;
import com.medapp.appointment.event.AppointmentCreatedEvent;
import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

@ExtendWith(MockitoExtension.class)
class AppointmentEventPublisherTest {
	@Mock
	private RabbitTemplate rabbitTemplate;

	@Test
	void publishesCreatedEventAsJsonPayloadToCreatedRoutingKey() {
		AppointmentEventPublisher publisher = new AppointmentEventPublisher(rabbitTemplate);
		Appointment appointment = appointment();
		DoctorProfileResponse doctor = new DoctorProfileResponse(
				7L, 42L, "Amira", "Ben Salem", "doctor@example.test");

		publisher.publishCreated(appointment, doctor);

		ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
		ArgumentCaptor<String> exchange = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<String> routingKey = ArgumentCaptor.forClass(String.class);
		verify(rabbitTemplate).convertAndSend(exchange.capture(), routingKey.capture(), payload.capture());
		assertEquals(RabbitMqConfiguration.APPOINTMENT_EXCHANGE, exchange.getValue());
		assertEquals(AppointmentEventPublisher.CREATED_ROUTING_KEY, routingKey.getValue());
		AppointmentCreatedEvent event = assertInstanceOf(AppointmentCreatedEvent.class, payload.getValue());
		assertEquals("doctor@example.test", event.doctorEmail());
		assertEquals("Amira Ben Salem", event.doctorName());
	}

	@Test
	void publishesCancelledEventWithCancellationTime() {
		AppointmentEventPublisher publisher = new AppointmentEventPublisher(rabbitTemplate);
		Instant cancelledAt = Instant.parse("2026-03-01T11:00:00Z");

		publisher.publishCancelled(appointment(), cancelledAt);

		ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
		ArgumentCaptor<String> exchange = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<String> routingKey = ArgumentCaptor.forClass(String.class);
		verify(rabbitTemplate).convertAndSend(exchange.capture(), routingKey.capture(), payload.capture());
		assertEquals(RabbitMqConfiguration.APPOINTMENT_EXCHANGE, exchange.getValue());
		assertEquals(AppointmentEventPublisher.CANCELLED_ROUTING_KEY, routingKey.getValue());
		AppointmentCancelledEvent event = assertInstanceOf(AppointmentCancelledEvent.class, payload.getValue());
		assertEquals(cancelledAt, event.cancelledAt());
	}

	private Appointment appointment() {
		return new Appointment("patient-1", "patient@example.test", 7L, 20L,
				LocalDateTime.parse("2026-03-01T14:00:00"), LocalDateTime.parse("2026-03-01T14:30:00"),
				"Checkup", Instant.parse("2026-03-01T10:00:00Z"));
	}
}