package com.medapp.appointment.service;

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
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AppointmentService {
	private final AppointmentRepository appointmentRepository;
	private final DoctorClient doctorClient;
	private final AppointmentEventPublisher eventPublisher;
	private final Clock clock;

	public Appointment book(CreateAppointmentRequest request, String patientId, String patientEmail) {
		DoctorSlotResponse slot = doctorClient.getSlot(request.slotId());
		if (slot == null || !slot.available()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The doctor slot is not available");
		}
		if (!slot.startTime().isAfter(LocalDateTime.now(clock))) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The doctor slot has already started");
		}
		if (slot.doctorId() == null || !slot.doctorId().equals(request.doctorId())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The slot does not belong to the requested doctor");
		}
		if (slot.startTime() == null || slot.endTime() == null || !slot.endTime().isAfter(slot.startTime())) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Doctor service returned invalid slot times");
		}
		DoctorProfileResponse doctor = doctorClient.getDoctorById(request.doctorId());
		if (doctor == null || !request.doctorId().equals(doctor.id())
				|| doctor.email() == null || doctor.email().isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Doctor service returned invalid notification details");
		}

		doctorClient.reserveSlot(request.slotId());
		Appointment appointment = new Appointment(patientId, patientEmail, request.doctorId(), request.slotId(),
				slot.startTime(), slot.endTime(), request.reason(), Instant.now(clock));
		try {
			appointment = appointmentRepository.saveAndFlush(appointment);
		} catch (RuntimeException saveFailure) {
			try {
				doctorClient.releaseSlot(request.slotId());
			} catch (RuntimeException compensationFailure) {
				saveFailure.addSuppressed(compensationFailure);
			}
			throw saveFailure;
		}
		eventPublisher.publishCreated(appointment, doctor);
		return appointment;
	}

	public Appointment getById(Long id, String userId, String role) {
		Appointment appointment = appointmentRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
		if ("PATIENT".equals(role) && !appointment.getPatientId().equals(userId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only view your own appointments");
		}
		if ("MEDECIN".equals(role) && !appointment.getDoctorId().equals(currentDoctorId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only view your own appointments");
		}
		if (!List.of("PATIENT", "MEDECIN", "ADMIN").contains(role)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot view appointments");
		}
		return appointment;
	}

	public List<Appointment> getForPatient(String patientId) {
		return appointmentRepository.findAllByPatientIdOrderByStartTimeAsc(patientId);
	}

	public List<Appointment> getForCurrentDoctor() {
		return appointmentRepository.findAllByDoctorIdOrderByStartTimeAsc(currentDoctorId());
	}

	public Appointment updateDoctorNote(Long id, String note) {
		Appointment appointment = appointmentRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
		if (!appointment.getDoctorId().equals(currentDoctorId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only update notes for your own appointments");
		}
		String normalizedNote = note == null ? null : note.trim();
		appointment.setDoctorNote(normalizedNote == null || normalizedNote.isEmpty() ? null : normalizedNote);
		return appointmentRepository.saveAndFlush(appointment);
	}

	public Appointment cancel(Long id, String patientId) {
		Appointment appointment = appointmentRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
		if (!appointment.getPatientId().equals(patientId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only cancel your own appointments");
		}
		if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Appointment is already cancelled");
		}
		LocalDateTime now = LocalDateTime.now(clock);
		if (now.isAfter(appointment.getStartTime().minusHours(2))) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Appointments cannot be cancelled less than two hours before they start");
		}

		doctorClient.releaseSlot(appointment.getSlotId());
		appointment.setStatus(AppointmentStatus.CANCELLED);
		Appointment saved = appointmentRepository.saveAndFlush(appointment);
		eventPublisher.publishCancelled(saved, Instant.now(clock));
		return saved;
	}

	private Long currentDoctorId() {
		DoctorProfileResponse doctor = doctorClient.getCurrentDoctor();
		if (doctor == null || doctor.id() == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No doctor profile is linked to this account");
		}
		return doctor.id();
	}
}