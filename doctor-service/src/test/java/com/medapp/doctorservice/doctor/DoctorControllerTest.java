package com.medapp.doctorservice.doctor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medapp.doctorservice.common.ApiExceptionHandler;
import com.medapp.doctorservice.slot.SlotResponse;
import com.medapp.doctorservice.slot.SlotService;
import com.medapp.doctorservice.slot.SlotStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.security.oauth2.jwt.Jwt;

class DoctorControllerTest {
	private DoctorService doctorService;
	private SlotService slotService;
	private MockMvc mockMvc;
	private ObjectMapper objectMapper;

	@BeforeEach
	void setUp() {
		doctorService = org.mockito.Mockito.mock(DoctorService.class);
		slotService = org.mockito.Mockito.mock(SlotService.class);
		objectMapper = new ObjectMapper().findAndRegisterModules();
		mockMvc = MockMvcBuilders.standaloneSetup(new DoctorController(doctorService, slotService))
				.setControllerAdvice(new ApiExceptionHandler()).build();
	}

	@Test
	void returnsAvailableSlotsForDoctorAndDate() throws Exception {
		LocalDate date = LocalDate.of(2030, 1, 2);
		when(slotService.availability(eq(1L), eq(date))).thenReturn(List.of(new SlotResponse(8L, 1L,
				LocalDateTime.of(2030, 1, 2, 9, 0), LocalDateTime.of(2030, 1, 2, 9, 30), SlotStatus.AVAILABLE)));

		mockMvc.perform(get("/doctors/1/availability").param("date", "2030-01-02"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(8))
				.andExpect(jsonPath("$[0].doctorId").value(1))
				.andExpect(jsonPath("$[0].status").value("AVAILABLE"));
	}

	@Test
	void resolvesAuthenticatedDoctorsOwnProfile() throws Exception {
		when(doctorService.getByUserId(19L)).thenReturn(new DoctorResponse(7L, 19L,
				"Amira", "Ben Salem", "Cardiology", "amira@example.test", "+21620000001", true));
		Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "none").claim("userId", 19L).build();

		DoctorResponse response = new DoctorController(doctorService, slotService).getCurrentDoctor(jwt);

		assertThat(response.id()).isEqualTo(7L);
		verify(doctorService).getByUserId(19L);
	}

	@Test
	void validatesDoctorPayload() throws Exception {
		mockMvc.perform(post("/doctors").contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new DoctorRequest(null, "", "", "", "bad-email", ""))))
				.andExpect(status().isBadRequest());
}
}