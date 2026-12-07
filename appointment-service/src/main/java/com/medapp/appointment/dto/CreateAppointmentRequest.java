package com.medapp.appointment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateAppointmentRequest(
		@NotNull @Positive Long doctorId,
		@NotNull @Positive Long slotId,
		@Size(max = 1000) String reason) {
}