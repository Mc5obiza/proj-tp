package com.medapp.appointment.client;

import com.medapp.appointment.dto.DoctorSlotResponse;
import com.medapp.appointment.dto.DoctorProfileResponse;
import feign.FeignException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DoctorClientFallbackFactory implements FallbackFactory<DoctorClient> {
	@Override
	public DoctorClient create(Throwable cause) {
		RuntimeException failure = mapFailure(cause);
		return new DoctorClient() {
			@Override
			public DoctorProfileResponse getCurrentDoctor() {
				throw failure;
			}

			@Override
			public DoctorProfileResponse getDoctorById(Long doctorId) {
				throw failure;
			}

			@Override
			public DoctorSlotResponse getSlot(Long slotId) {
				throw failure;
			}

			@Override
			public void reserveSlot(Long slotId) {
				throw failure;
			}

			@Override
			public void releaseSlot(Long slotId) {
				throw failure;
			}
		};
	}

	private RuntimeException mapFailure(Throwable cause) {
		if (cause instanceof FeignException feignException) {
			if (feignException.status() == HttpStatus.CONFLICT.value()) {
				return new ResponseStatusException(HttpStatus.CONFLICT, "The doctor slot is no longer available", cause);
			}
			if (feignException.status() >= 400 && feignException.status() < 500) {
				return new ResponseStatusException(HttpStatus.valueOf(feignException.status()),
						"Doctor service rejected the request", cause);
			}
		}
		return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
				"Doctor service is unavailable", cause);
	}
}