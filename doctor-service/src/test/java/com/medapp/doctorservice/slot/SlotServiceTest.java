package com.medapp.doctorservice.slot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medapp.doctorservice.common.ConflictException;
import com.medapp.doctorservice.common.ForbiddenOperationException;
import com.medapp.doctorservice.doctor.Doctor;
import com.medapp.doctorservice.doctor.DoctorRepository;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SlotServiceTest {
	@Mock
	private SlotRepository slotRepository;
	@Mock
	private DoctorRepository doctorRepository;
	@InjectMocks
	private SlotService slotService;

	@Test
	void doesNotReturnAvailabilityForDatesThatHavePassed() {
		LocalDate pastDate = LocalDate.now().minusDays(1);
		when(slotRepository.findAvailability(any(), any(), any(), any())).thenReturn(java.util.List.of());

		assertThat(slotService.availability(1L, pastDate)).isEmpty();
		verify(slotRepository).findAvailability(eq(1L), eq(SlotStatus.AVAILABLE),
				org.mockito.ArgumentMatchers.argThat(from -> from.isAfter(pastDate.plusDays(1).atStartOfDay())),
				eq(pastDate.plusDays(1).atStartOfDay()));
	}

	@Test
	void rejectsNonIncreasingTimesBeforeAccessingRepositories() {
		LocalDateTime start = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS);

		assertThatThrownBy(() -> slotService.create(1L, new SlotRequest(start, start), 4L, false))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("before");
		verify(doctorRepository, never()).findByIdForUpdate(any());
	}

	@Test
	void rejectsSlotsInThePast() {
		LocalDateTime start = LocalDateTime.now().minusMinutes(2);

		assertThatThrownBy(() -> slotService.create(1L, new SlotRequest(start, start.plusMinutes(30)), 4L, false))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("past");
		verify(doctorRepository, never()).findByIdForUpdate(any());
	}

	@Test
	void rejectsOverlappingSlots() {
		Doctor doctor = doctor(4L);
		LocalDateTime start = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS);
		when(doctorRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(doctor));
		when(slotRepository.existsOverlappingSlot(1L, start, start.plusMinutes(30))).thenReturn(true);

		assertThatThrownBy(() -> slotService.create(1L, new SlotRequest(start, start.plusMinutes(30)), 4L, false))
				.isInstanceOf(ConflictException.class);
		verify(slotRepository, never()).saveAndFlush(any());
	}

	@Test
	void onlyOwningDoctorMayCreateSlots() {
		Doctor doctor = doctor(4L);
		LocalDateTime start = LocalDateTime.now().plusDays(1);
		when(doctorRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(doctor));

		assertThatThrownBy(() -> slotService.create(1L, new SlotRequest(start, start.plusMinutes(30)), 5L, false))
				.isInstanceOf(ForbiddenOperationException.class);
		verify(slotRepository, never()).existsOverlappingSlot(any(), any(), any());
	}

	@Test
	void reservesAvailableSlotAndReturnsReservedState() {
		Slot slot = new Slot();
		slot.setId(12L);
		slot.setDoctor(doctor(4L));
		slot.setStartTime(LocalDateTime.now().plusDays(1));
		slot.setEndTime(slot.getStartTime().plusMinutes(30));
		slot.setStatus(SlotStatus.AVAILABLE);
		when(slotRepository.findByIdWithDoctor(12L)).thenReturn(Optional.of(slot));
		when(slotRepository.saveAndFlush(slot)).thenAnswer(invocation -> invocation.getArgument(0));

		assertThat(slotService.reserve(12L).status()).isEqualTo(SlotStatus.RESERVED);
	}

	@Test
	void rejectsReservationWhenSlotIsAlreadyReserved() {
		Slot slot = new Slot();
		slot.setStatus(SlotStatus.RESERVED);
		when(slotRepository.findByIdWithDoctor(12L)).thenReturn(Optional.of(slot));

		assertThatThrownBy(() -> slotService.reserve(12L)).isInstanceOf(ConflictException.class);
		verify(slotRepository, never()).saveAndFlush(any());
	}

	private Doctor doctor(Long userId) {
		Doctor doctor = new Doctor();
		doctor.setId(1L);
		doctor.setUserId(userId);
		return doctor;
	}
}