package com.medapp.doctorservice.doctor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DoctorServiceTest {
	@Mock
	private DoctorRepository doctorRepository;

	@InjectMocks
	private DoctorService doctorService;

	@Test
	void createsDoctorFromValidatedRequest() {
		Doctor doctor = new Doctor();
		doctor.setId(7L);
		when(doctorRepository.save(any(Doctor.class))).thenReturn(doctor);

		DoctorResponse result = doctorService.create(new DoctorRequest(19L, " Amira ", "Ben Salem",
				"Cardiology", "amira@example.test", "+21620000001"));

		assertThat(result.id()).isEqualTo(7L);
		verify(doctorRepository).save(any(Doctor.class));
	}

	@Test
	void resolvesDoctorProfileByAuthenticatedUserId() {
		Doctor doctor = new Doctor();
		doctor.setId(7L);
		doctor.setUserId(19L);
		doctor.setFirstName("Amira");
		doctor.setLastName("Ben Salem");
		doctor.setSpecialty("Cardiology");
		when(doctorRepository.findByUserIdAndActiveTrue(19L)).thenReturn(java.util.Optional.of(doctor));

		DoctorResponse result = doctorService.getByUserId(19L);

		assertThat(result.id()).isEqualTo(7L);
		assertThat(result.userId()).isEqualTo(19L);
		verify(doctorRepository).findByUserIdAndActiveTrue(19L);
	}
}