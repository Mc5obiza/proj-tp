package com.medapp.appointment.web;

import com.medapp.appointment.domain.Appointment;
import com.medapp.appointment.dto.AppointmentResponse;
import com.medapp.appointment.dto.CreateAppointmentRequest;
import com.medapp.appointment.dto.UpdateDoctorNoteRequest;
import com.medapp.appointment.service.AppointmentService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/appointments")
@RequiredArgsConstructor
public class AppointmentController {
	private final AppointmentService appointmentService;

	@PostMapping
	public ResponseEntity<AppointmentResponse> book(@Valid @RequestBody CreateAppointmentRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		Appointment appointment = appointmentService.book(request, userId(jwt), jwt.getSubject());
		return ResponseEntity.created(URI.create("/appointments/" + appointment.getId()))
				.body(AppointmentResponse.from(appointment));
	}

	@GetMapping("/{id}")
	public AppointmentResponse getById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		Appointment appointment = appointmentService.getById(id, userId(jwt), jwt.getClaimAsString("role"));
		return "PATIENT".equals(jwt.getClaimAsString("role"))
				? AppointmentResponse.forPatient(appointment)
				: AppointmentResponse.from(appointment);
	}

	@GetMapping("/me")
	public List<AppointmentResponse> getMine(@AuthenticationPrincipal Jwt jwt) {
		return appointmentService.getForPatient(userId(jwt)).stream().map(AppointmentResponse::forPatient).toList();
	}

	@GetMapping("/doctor/me")
	public List<AppointmentResponse> getForCurrentDoctor() {
		return appointmentService.getForCurrentDoctor().stream().map(AppointmentResponse::from).toList();
	}

	@PutMapping("/{id}/doctor-note")
	public AppointmentResponse updateDoctorNote(@PathVariable Long id,
			@Valid @RequestBody UpdateDoctorNoteRequest request) {
		return AppointmentResponse.from(appointmentService.updateDoctorNote(id, request.note()));
	}

	@PutMapping("/{id}/cancel")
	public AppointmentResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return AppointmentResponse.forPatient(appointmentService.cancel(id, userId(jwt)));
	}

	private String userId(Jwt jwt) {
		Object userId = jwt.getClaim("userId");
		if (userId == null || userId.toString().isBlank() || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "JWT must contain userId and subject");
		}
		return userId.toString();
	}
}