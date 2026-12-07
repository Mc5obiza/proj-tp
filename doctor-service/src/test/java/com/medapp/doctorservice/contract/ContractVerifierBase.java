package com.medapp.doctorservice.contract;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import com.medapp.doctorservice.common.ApiExceptionHandler;
import com.medapp.doctorservice.common.ConflictException;
import com.medapp.doctorservice.doctor.DoctorController;
import com.medapp.doctorservice.doctor.DoctorResponse;
import com.medapp.doctorservice.doctor.DoctorService;
import com.medapp.doctorservice.slot.SlotController;
import com.medapp.doctorservice.slot.SlotResponse;
import com.medapp.doctorservice.slot.SlotService;
import com.medapp.doctorservice.slot.SlotStatus;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

public abstract class ContractVerifierBase {
	protected MockMvc mockMvc;
	private DoctorService doctorService;
	private SlotService slotService;

	@BeforeEach
	void setupContractMvc() {
		doctorService = mock(DoctorService.class);
		slotService = mock(SlotService.class);
		when(doctorService.get(7L)).thenReturn(new DoctorResponse(7L, 42L, "Amira", "Ben Salem",
				"Cardiology", "doctor@example.test", "+21620000001", true));
		SlotResponse availableSlot = new SlotResponse(10L, 7L,
				LocalDateTime.parse("2030-01-02T09:00:00"), LocalDateTime.parse("2030-01-02T09:30:00"),
				SlotStatus.AVAILABLE);
		when(slotService.availability(eq(7L), any(LocalDate.class))).thenReturn(List.of(availableSlot));
		when(slotService.get(10L)).thenReturn(availableSlot);
		when(slotService.reserve(10L)).thenReturn(new SlotResponse(10L, 7L,
				LocalDateTime.parse("2030-01-02T09:00:00"), LocalDateTime.parse("2030-01-02T09:30:00"),
				SlotStatus.RESERVED));
		doThrow(new ConflictException("The slot is already reserved")).when(slotService).reserve(11L);
		mockMvc = MockMvcBuilders.standaloneSetup(new DoctorController(doctorService, slotService),
				new SlotController(slotService))
				.setControllerAdvice(new ApiExceptionHandler())
				.setMessageConverters(new MappingJackson2HttpMessageConverter(new ObjectMapper()
						.findAndRegisterModules().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)))
				.build();
		RestAssuredMockMvc.mockMvc(mockMvc);
	}
}