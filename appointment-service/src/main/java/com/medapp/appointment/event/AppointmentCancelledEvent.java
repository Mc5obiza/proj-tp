package com.medapp.appointment.event;

import com.medapp.appointment.domain.Appointment;
import java.time.Instant;
import java.time.LocalDateTime;

public record AppointmentCancelledEvent(
		Long appointmentId,
		String patientEmail,
		Long doctorId,
		Long slotId,
		LocalDateTime startTime,
		LocalDateTime endTime,
		Instant createdAt,
		Instant cancelledAt) {
	public static AppointmentCancelledEvent from(Appointment appointment, Instant cancelledAt) {
		return new AppointmentCancelledEvent(appointment.getId(), appointment.getPatientEmail(),
				appointment.getDoctorId(), appointment.getSlotId(), appointment.getStartTime(),
				appointment.getEndTime(), appointment.getCreatedAt(), cancelledAt);
	}
}