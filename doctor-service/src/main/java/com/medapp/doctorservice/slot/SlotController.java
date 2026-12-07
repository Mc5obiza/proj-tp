package com.medapp.doctorservice.slot;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/slots")
public class SlotController {
	private final SlotService slotService;

	public SlotController(SlotService slotService) {
		this.slotService = slotService;
	}

	@GetMapping("/{id}")
	public SlotResponse get(@PathVariable Long id) {
		return slotService.get(id);
	}

	@PutMapping("/{id}/reserve")
	@PreAuthorize("hasAnyRole('PATIENT', 'MEDECIN', 'ADMIN')")
	public SlotResponse reserve(@PathVariable Long id) {
		return slotService.reserve(id);
	}

	@PutMapping("/{id}/release")
	@PreAuthorize("hasAnyRole('PATIENT', 'MEDECIN', 'ADMIN')")
	public SlotResponse release(@PathVariable Long id) {
		return slotService.release(id);
	}
}