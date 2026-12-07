package com.medapp.appointment.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.medapp.appointment.domain.Appointment;
import com.medapp.appointment.domain.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest(properties = "spring.datasource.url=jdbc:h2:mem:appointment-repository;DB_CLOSE_DELAY=-1")
class AppointmentRepositoryTest {
	@Autowired
	private AppointmentRepository repository;

	@Test
	void storesAppointmentAndFindsItByPatientAndDoctor() {
		Appointment appointment = new Appointment("patient-4", "patient@example.test", 12L, 30L,
				LocalDateTime.parse("2026-03-01T12:00:00"), LocalDateTime.parse("2026-03-01T12:30:00"),
				"Consultation", Instant.parse("2026-03-01T10:00:00Z"));
		appointment = repository.saveAndFlush(appointment);

		assertTrue(appointment.getId() > 0);
		assertEquals(AppointmentStatus.CONFIRMED, repository.findById(appointment.getId()).orElseThrow().getStatus());
		assertEquals(1, repository.findAllByPatientIdOrderByStartTimeAsc("patient-4").size());
		assertEquals(1, repository.findAllByDoctorIdOrderByStartTimeAsc(12L).size());
	}
}