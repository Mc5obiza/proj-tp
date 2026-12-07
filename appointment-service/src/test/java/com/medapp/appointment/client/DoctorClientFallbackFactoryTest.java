package com.medapp.appointment.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class DoctorClientFallbackFactoryTest {
	@Test
	void reportsServiceUnavailableWhenDoctorServiceCannotBeReached() {
		DoctorClient fallback = new DoctorClientFallbackFactory().create(new IOException("connection refused"));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> fallback.getSlot(10L));

		assertEquals(503, exception.getStatusCode().value());
	}
}