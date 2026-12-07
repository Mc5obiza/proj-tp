package com.medapp.appointment.event;

import com.medapp.appointment.domain.Appointment;
import com.medapp.appointment.dto.DoctorProfileResponse;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record AppointmentCreatedEvent(
		Long appointmentId,
		String patientEmail,
		String doctorEmail,
		String doctorName,
		Long doctorId,
		Long slotId,
		LocalDateTime startTime,
		LocalDateTime endTime,
		Instant createdAt) {
	public static AppointmentCreatedEvent from(Appointment appointment, DoctorProfileResponse doctor) {
		String doctorName = Stream.of(doctor.firstName(), doctor.lastName())
				.filter(name -> name != null && !name.isBlank())
				.collect(Collectors.joining(" "));
		return new AppointmentCreatedEvent(appointment.getId(), appointment.getPatientEmail(), doctor.email(),
				doctorName, appointment.getDoctorId(), appointment.getSlotId(), appointment.getStartTime(),
				appointment.getEndTime(), appointment.getCreatedAt());
	}
}