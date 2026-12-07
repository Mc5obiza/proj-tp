package com.medapp.doctorservice.slot;

import com.medapp.doctorservice.common.ConflictException;
import com.medapp.doctorservice.common.ForbiddenOperationException;
import com.medapp.doctorservice.common.ResourceNotFoundException;
import com.medapp.doctorservice.doctor.Doctor;
import com.medapp.doctorservice.doctor.DoctorRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SlotService {
	private final SlotRepository slotRepository;
	private final DoctorRepository doctorRepository;

	public SlotService(SlotRepository slotRepository, DoctorRepository doctorRepository) {
		this.slotRepository = slotRepository;
		this.doctorRepository = doctorRepository;
	}

	@Transactional
	public SlotResponse create(Long doctorId, SlotRequest request, Long userId, boolean administrator) {
		LocalDateTime startTime = request.startTime().truncatedTo(ChronoUnit.MICROS);
		LocalDateTime endTime = request.endTime().truncatedTo(ChronoUnit.MICROS);
		validateTimes(startTime, endTime);
		Doctor doctor = doctorRepository.findByIdForUpdate(doctorId)
				.filter(Doctor::isActive)
				.orElseThrow(() -> new ResourceNotFoundException("Doctor " + doctorId + " was not found"));
		if (!administrator && (userId == null || !userId.equals(doctor.getUserId()))) {
			throw new ForbiddenOperationException("Only the owning doctor may create availability slots");
		}
		if (slotRepository.existsOverlappingSlot(doctorId, startTime, endTime)) {
			throw new ConflictException("The slot overlaps an existing slot");
		}
		Slot slot = new Slot();
		slot.setDoctor(doctor);
		slot.setStartTime(startTime);
		slot.setEndTime(endTime);
		slot.setStatus(SlotStatus.AVAILABLE);
		return SlotResponse.from(slotRepository.saveAndFlush(slot));
	}

	@Transactional(readOnly = true)
	public List<SlotResponse> availability(Long doctorId, LocalDate date) {
		LocalDateTime from = date.atStartOfDay();
		LocalDateTime now = LocalDateTime.now();
		if (from.isBefore(now)) {
			from = now;
		}
		return slotRepository.findAvailability(doctorId, SlotStatus.AVAILABLE, from, date.plusDays(1).atStartOfDay())
				.stream().map(SlotResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public SlotResponse get(Long id) {
		return SlotResponse.from(findSlot(id));
	}

	@Transactional
	public SlotResponse reserve(Long id) {
		Slot slot = findSlot(id);
		if (slot.getStatus() != SlotStatus.AVAILABLE) {
			throw new ConflictException("The slot is already reserved");
		}
		slot.setStatus(SlotStatus.RESERVED);
		try {
			return SlotResponse.from(slotRepository.saveAndFlush(slot));
		} catch (ObjectOptimisticLockingFailureException exception) {
			throw new ConflictException("The slot was reserved by another request");
		}
	}

	@Transactional
	public SlotResponse release(Long id) {
		Slot slot = findSlot(id);
		if (slot.getStatus() != SlotStatus.RESERVED) {
			throw new ConflictException("The slot is not reserved");
		}
		slot.setStatus(SlotStatus.AVAILABLE);
		try {
			return SlotResponse.from(slotRepository.saveAndFlush(slot));
		} catch (ObjectOptimisticLockingFailureException exception) {
			throw new ConflictException("The slot changed while it was being released");
		}
	}

	private Slot findSlot(Long id) {
		return slotRepository.findByIdWithDoctor(id)
				.orElseThrow(() -> new ResourceNotFoundException("Slot " + id + " was not found"));
	}

	private void validateTimes(LocalDateTime startTime, LocalDateTime endTime) {
		if (!startTime.isBefore(endTime)) {
			throw new IllegalArgumentException("startTime must be before endTime");
		}
		if (startTime.isBefore(LocalDateTime.now())) {
			throw new IllegalArgumentException("A slot cannot start in the past");
		}
	}
}