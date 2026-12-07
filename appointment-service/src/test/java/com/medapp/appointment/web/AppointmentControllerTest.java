package com.medapp.appointment.web;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.medapp.appointment.security.SecurityConfiguration;
import com.medapp.appointment.domain.Appointment;
import com.medapp.appointment.service.AppointmentService;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AppointmentController.class)
@Import(SecurityConfiguration.class)
class AppointmentControllerTest {
	@Autowired
	private MockMvc mockMvc;
	@MockBean
	private AppointmentService appointmentService;
	@MockBean
	private JwtDecoder jwtDecoder;

	@Test
	void listsAppointmentsForAuthenticatedPatientClaim() throws Exception {
		when(appointmentService.getForPatient("42")).thenReturn(List.of());

		mockMvc.perform(get("/appointments/me").with(jwt().jwt(token -> token
				.claim("userId", 42L).claim("role", "PATIENT").subject("patient@example.test"))
				.authorities(new SimpleGrantedAuthority("ROLE_PATIENT"))))
				.andExpect(status().isOk());

		verify(appointmentService).getForPatient("42");
	}

	@Test
	void rejectsCreateRequestWithInvalidDoctorId() throws Exception {
		mockMvc.perform(post("/appointments").contentType(MediaType.APPLICATION_JSON)
				.content("{\"doctorId\":0,\"slotId\":3,\"reason\":\"Checkup\"}")
				.with(jwt().jwt(token -> token.claim("userId", 42L).claim("role", "PATIENT")
						.subject("patient@example.test")).authorities(new SimpleGrantedAuthority("ROLE_PATIENT"))))
				.andExpect(status().isBadRequest());
	}

	@Test
	void deniesPatientAccessToDoctorAppointmentList() throws Exception {
		mockMvc.perform(get("/appointments/doctor/me").with(jwt().jwt(token -> token
				.claim("userId", 42L).claim("role", "PATIENT").subject("patient@example.test"))))
				.andExpect(status().isForbidden());
	}

	@Test
	void deniesPatientsAccessToDoctorClinicalNotes() throws Exception {
		mockMvc.perform(put("/appointments/8/doctor-note").contentType(MediaType.APPLICATION_JSON)
				.content("{\"note\":\"private\"}")
				.with(jwt().jwt(token -> token.claim("userId", 42L).claim("role", "PATIENT")
						.subject("patient@example.test")).authorities(new SimpleGrantedAuthority("ROLE_PATIENT"))))
				.andExpect(status().isForbidden());
	}

	@Test
	void allowsDoctorsToLoadOnlyTheirAppointmentList() throws Exception {
		when(appointmentService.getForCurrentDoctor()).thenReturn(List.of());

		mockMvc.perform(get("/appointments/doctor/me").with(jwt().jwt(token -> token
				.claim("userId", 17L).claim("role", "MEDECIN").subject("doctor@example.test"))
				.authorities(new SimpleGrantedAuthority("ROLE_MEDECIN"))))
				.andExpect(status().isOk());

		verify(appointmentService).getForCurrentDoctor();
	}

	@Test
	void hidesPrivateDoctorNotesFromPatientAppointmentLookup() throws Exception {
		Appointment appointment = new Appointment("42", "patient@example.test", 7L, 20L,
				LocalDateTime.parse("2030-01-02T09:00:00"), LocalDateTime.parse("2030-01-02T09:30:00"),
				"Checkup", Instant.parse("2029-12-01T10:00:00Z"));
		appointment.setId(8L);
		appointment.setDoctorNote("Private clinical note");
		when(appointmentService.getById(8L, "42", "PATIENT")).thenReturn(appointment);

		mockMvc.perform(get("/appointments/8").with(jwt().jwt(token -> token
				.claim("userId", 42L).claim("role", "PATIENT").subject("patient@example.test"))
				.authorities(new SimpleGrantedAuthority("ROLE_PATIENT"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.doctorNote").value(org.hamcrest.Matchers.nullValue()));
	}
}