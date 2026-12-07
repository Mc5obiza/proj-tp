package com.medapp.appointment.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.medapp.appointment.AppointmentServiceApplication;
import com.medapp.appointment.dto.DoctorProfileResponse;
import com.medapp.appointment.dto.DoctorSlotResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(classes = AppointmentServiceApplication.class, properties = {
		"spring.datasource.url=jdbc:h2:mem:doctor-contract;DB_CLOSE_DELAY=-1",
		"eureka.client.enabled=false",
		"doctor.service.url=http://localhost:8090"
})
@AutoConfigureStubRunner(ids = "com.medapp:doctor-service:+:stubs:8090", stubsMode = StubRunnerProperties.StubsMode.LOCAL)
@ActiveProfiles("test")
class DoctorClientContractTest {
	@Autowired
	private DoctorClient doctorClient;

	@Test
	void getsDoctorContactDetailsById() {
		DoctorProfileResponse doctor = doctorClient.getDoctorById(7L);

		assertEquals(7L, doctor.id());
		assertEquals("doctor@example.test", doctor.email());
	}

	@Test
	void deserializesAvailableSlotAndReservesIt() {
		DoctorSlotResponse slot = doctorClient.getSlot(10L);

		assertEquals(10L, slot.id());
		assertEquals(7L, slot.doctorId());
		assertTrue(slot.available());
		doctorClient.reserveSlot(10L);
	}

	@Test
	void keepsConflictResponseForAlreadyReservedSlot() {
		ResponseStatusException conflict = assertThrows(ResponseStatusException.class,
				() -> doctorClient.reserveSlot(11L));

		assertEquals(409, conflict.getStatusCode().value());
	}
}