package com.medapp.doctorservice.slot;

import java.time.LocalDateTime;

public record SlotResponse(Long id, Long doctorId, LocalDateTime startTime, LocalDateTime endTime, SlotStatus status) {
	static SlotResponse from(Slot slot) {
		return new SlotResponse(slot.getId(), slot.getDoctor().getId(), slot.getStartTime(), slot.getEndTime(),
				slot.getStatus());
	}
}