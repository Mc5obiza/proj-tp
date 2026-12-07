package com.medapp.doctorservice.doctor;

public record DoctorResponse(
		Long id,
		Long userId,
		String firstName,
		String lastName,
		String specialty,
		String email,
		String phone,
		boolean active) {
	static DoctorResponse from(Doctor doctor) {
		return new DoctorResponse(doctor.getId(), doctor.getUserId(), doctor.getFirstName(),
				doctor.getLastName(), doctor.getSpecialty(), doctor.getEmail(), doctor.getPhone(), doctor.isActive());
	}
}