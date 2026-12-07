package com.medapp.appointment.dto;

import java.time.LocalDateTime;

public record DoctorSlotResponse(
		Long id,
		Long doctorId,
		LocalDateTime startTime,
		LocalDateTime endTime,
		Status status) {
	public boolean available() {
		return status == Status.AVAILABLE;
	}

	public enum Status {
		AVAILABLE,
		RESERVED
	}
}