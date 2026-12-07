package com.medapp.appointment.messaging;

import com.medapp.appointment.domain.Appointment;
import com.medapp.appointment.dto.DoctorProfileResponse;
import com.medapp.appointment.event.AppointmentCancelledEvent;
import com.medapp.appointment.event.AppointmentCreatedEvent;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AppointmentEventPublisher {
	public static final String CREATED_ROUTING_KEY = "appointment.created";
	public static final String CANCELLED_ROUTING_KEY = "appointment.cancelled";

	private final RabbitTemplate rabbitTemplate;

	public void publishCreated(Appointment appointment, DoctorProfileResponse doctor) {
		rabbitTemplate.convertAndSend(RabbitMqConfiguration.APPOINTMENT_EXCHANGE, CREATED_ROUTING_KEY,
				AppointmentCreatedEvent.from(appointment, doctor));
	}

	public void publishCancelled(Appointment appointment, Instant cancelledAt) {
		rabbitTemplate.convertAndSend(RabbitMqConfiguration.APPOINTMENT_EXCHANGE, CANCELLED_ROUTING_KEY,
				AppointmentCancelledEvent.from(appointment, cancelledAt));
	}
}