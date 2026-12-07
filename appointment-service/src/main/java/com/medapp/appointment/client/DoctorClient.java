package com.medapp.appointment.client;

import com.medapp.appointment.dto.DoctorSlotResponse;
import com.medapp.appointment.dto.DoctorProfileResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

@FeignClient(name = "doctor-service", url = "${doctor.service.url:}",
		configuration = DoctorFeignConfiguration.class, fallbackFactory = DoctorClientFallbackFactory.class)
public interface DoctorClient {
	@GetMapping("/doctors/me")
	DoctorProfileResponse getCurrentDoctor();

	@GetMapping("/doctors/{id}")
	DoctorProfileResponse getDoctorById(@PathVariable("id") Long doctorId);

	@GetMapping("/slots/{id}")
	DoctorSlotResponse getSlot(@PathVariable("id") Long slotId);

	@PutMapping("/slots/{id}/reserve")
	void reserveSlot(@PathVariable("id") Long slotId);

	@PutMapping("/slots/{id}/release")
	void releaseSlot(@PathVariable("id") Long slotId);
}