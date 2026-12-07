package com.medapp.appointment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medapp.appointment.client.DoctorClient;
import com.medapp.appointment.domain.Appointment;
import com.medapp.appointment.domain.AppointmentStatus;
import com.medapp.appointment.dto.CreateAppointmentRequest;
import com.medapp.appointment.dto.DoctorProfileResponse;
import com.medapp.appointment.dto.DoctorSlotResponse;
import com.medapp.appointment.messaging.AppointmentEventPublisher;
import com.medapp.appointment.repository.AppointmentRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {
	private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

	@Mock
	private AppointmentRepository repository;
	@Mock
	private DoctorClient doctorClient;
	@Mock
	private AppointmentEventPublisher eventPublisher;

	private AppointmentService service;
	private LocalDateTime startTime;

	@BeforeEach
	void setUp() {
		service = new AppointmentService(repository, doctorClient, eventPublisher, Clock.fixed(NOW, ZoneOffset.UTC));
		startTime = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC).plusHours(4);
	}

	@Test
	void savesClinicalNoteOnlyForOwningDoctor() {
		Appointment appointment = appointment("patient-1");
		when(repository.findById(8L)).thenReturn(Optional.of(appointment));
		when(doctorClient.getCurrentDoctor()).thenReturn(doctorProfile());
		when(repository.saveAndFlush(appointment)).thenReturn(appointment);

		Appointment updated = service.updateDoctorNote(8L, "  Follow-up required.  ");

		assertEquals("Follow-up required.", updated.getDoctorNote());
		verify(repository).saveAndFlush(appointment);
	}

	@Test
	void rejectsClinicalNoteFromAnotherDoctor() {
		Appointment appointment = appointment("patient-1");
		when(repository.findById(8L)).thenReturn(Optional.of(appointment));
		when(doctorClient.getCurrentDoctor()).thenReturn(new DoctorProfileResponse(99L, 100L, null, null, null));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.updateDoctorNote(8L, "Private note"));

		assertEquals(403, exception.getStatusCode().value());
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void booksAndPublishesOnlyAfterSlotIsReservedAndSaved() {
		when(doctorClient.getSlot(20L)).thenReturn(slot(true));
		when(doctorClient.getDoctorById(7L)).thenReturn(doctorProfile());
		when(repository.saveAndFlush(any(Appointment.class))).thenAnswer(invocation -> {
			Appointment appointment = invocation.getArgument(0);
			appointment.setId(5L);
			return appointment;
		});

		Appointment appointment = service.book(new CreateAppointmentRequest(7L, 20L, "Checkup"), "patient-1",
				"patient@example.test");

		assertEquals(AppointmentStatus.CONFIRMED, appointment.getStatus());
		assertEquals("patient-1", appointment.getPatientId());
		verify(doctorClient).reserveSlot(20L);
		verify(repository).saveAndFlush(appointment);
		verify(eventPublisher).publishCreated(appointment, doctorProfile());
		verify(doctorClient, never()).releaseSlot(20L);
	}

	@Test
	void releasesSlotWhenSavingAppointmentFails() {
		when(doctorClient.getSlot(20L)).thenReturn(slot(true));
		when(doctorClient.getDoctorById(7L)).thenReturn(doctorProfile());
		when(repository.saveAndFlush(any(Appointment.class))).thenThrow(new IllegalStateException("database failure"));

		assertThrows(IllegalStateException.class,
				() -> service.book(new CreateAppointmentRequest(7L, 20L, null), "patient-1", "patient@example.test"));

		verify(doctorClient).reserveSlot(20L);
		verify(doctorClient).releaseSlot(20L);
		verify(eventPublisher, never()).publishCreated(any(), any());
	}

	@Test
	void rejectsUnavailableSlotBeforeReserving() {
		when(doctorClient.getSlot(20L)).thenReturn(slot(false));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.book(new CreateAppointmentRequest(7L, 20L, null), "patient-1", "patient@example.test"));

		assertEquals(409, exception.getStatusCode().value());
		verify(doctorClient, never()).reserveSlot(20L);
	}

	@Test
	void rejectsSlotThatHasAlreadyStartedBeforeReserving() {
		DoctorSlotResponse pastSlot = new DoctorSlotResponse(20L, 7L, startTime.minusHours(5),
				startTime.minusHours(4).plusMinutes(30), DoctorSlotResponse.Status.AVAILABLE);
		when(doctorClient.getSlot(20L)).thenReturn(pastSlot);

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.book(new CreateAppointmentRequest(7L, 20L, null), "patient-1", "patient@example.test"));

		assertEquals(409, exception.getStatusCode().value());
		verify(doctorClient, never()).reserveSlot(20L);
	}

	@Test
	void rejectsCancellationByAnotherPatient() {
		when(repository.findById(8L)).thenReturn(Optional.of(appointment("owner")));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.cancel(8L, "other"));

		assertEquals(403, exception.getStatusCode().value());
		verify(doctorClient, never()).releaseSlot(any());
	}

	@Test
	void rejectsCancellationWithinTwoHoursOfStart() {
		Appointment appointment = appointment("patient-1");
		appointment.setStartTime(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC).plusMinutes(90));
		when(repository.findById(8L)).thenReturn(Optional.of(appointment));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.cancel(8L, "patient-1"));

		assertEquals(409, exception.getStatusCode().value());
		verify(doctorClient, never()).releaseSlot(any());
	}

	@Test
	void releasesSlotAndPublishesCancellationEvent() {
		Appointment appointment = appointment("patient-1");
		when(repository.findById(8L)).thenReturn(Optional.of(appointment));
		when(repository.saveAndFlush(appointment)).thenReturn(appointment);

		Appointment cancelled = service.cancel(8L, "patient-1");

		assertEquals(AppointmentStatus.CANCELLED, cancelled.getStatus());
		verify(doctorClient).releaseSlot(20L);
		verify(eventPublisher).publishCancelled(appointment, NOW);
	}

	private DoctorSlotResponse slot(boolean available) {
		return new DoctorSlotResponse(20L, 7L, startTime, startTime.plusMinutes(30),
				available ? DoctorSlotResponse.Status.AVAILABLE : DoctorSlotResponse.Status.RESERVED);
	}

	private DoctorProfileResponse doctorProfile() {
		return new DoctorProfileResponse(7L, 42L, "Amira", "Ben Salem", "doctor@example.test");
	}

	private Appointment appointment(String patientId) {
		Appointment appointment = new Appointment(patientId, "patient@example.test", 7L, 20L, startTime,
				startTime.plusMinutes(30), "Checkup", NOW);
		appointment.setId(8L);
		return appointment;
	}
}