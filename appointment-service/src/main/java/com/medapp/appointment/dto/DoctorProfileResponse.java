package com.medapp.appointment.dto;

public record DoctorProfileResponse(
		Long id,
		Long userId,
		String firstName,
		String lastName,
		String email) {
}
