package com.medapp.appointment.dto;

import com.medapp.appointment.domain.Appointment;
import com.medapp.appointment.domain.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDateTime;

public record AppointmentResponse(
		Long id,
		String patientId,
		String patientEmail,
		Long doctorId,
		Long slotId,
		LocalDateTime startTime,
		LocalDateTime endTime,
		AppointmentStatus status,
		String reason,
		Instant createdAt,
		String doctorNote) {
	public static AppointmentResponse from(Appointment appointment) {
		return new AppointmentResponse(appointment.getId(), appointment.getPatientId(),
				appointment.getPatientEmail(), appointment.getDoctorId(), appointment.getSlotId(),
				appointment.getStartTime(), appointment.getEndTime(), appointment.getStatus(),
				appointment.getReason(), appointment.getCreatedAt(), appointment.getDoctorNote());
	}

	public static AppointmentResponse forPatient(Appointment appointment) {
		return new AppointmentResponse(appointment.getId(), appointment.getPatientId(),
				appointment.getPatientEmail(), appointment.getDoctorId(), appointment.getSlotId(),
				appointment.getStartTime(), appointment.getEndTime(), appointment.getStatus(),
				appointment.getReason(), appointment.getCreatedAt(), null);
	}
}