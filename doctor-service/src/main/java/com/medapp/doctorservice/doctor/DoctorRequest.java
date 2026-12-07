package com.medapp.doctorservice.doctor;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record DoctorRequest(
		@NotNull Long userId,
		@NotBlank String firstName,
		@NotBlank String lastName,
		@NotBlank String specialty,
		@NotBlank @Email String email,
		@NotBlank String phone) {
}