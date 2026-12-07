package com.medapp.doctorservice.slot;

import static org.assertj.core.api.Assertions.assertThat;

import com.medapp.doctorservice.doctor.Doctor;
import com.medapp.doctorservice.doctor.DoctorRepository;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import jakarta.persistence.EntityManager;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class SlotRepositoryTest {
	@Autowired
	private DoctorRepository doctorRepository;
	@Autowired
	private SlotRepository slotRepository;
	@Autowired
	private EntityManager entityManager;

	@Test
	void storesVersionedSlotsAndFindsOverlaps() {
		Doctor doctor = new Doctor();
		doctor.setUserId(22L);
		doctor.setFirstName("Test");
		doctor.setLastName("Doctor");
		doctor.setSpecialty("General");
		doctor.setEmail("test@example.test");
		doctor.setPhone("123");
		doctor = doctorRepository.saveAndFlush(doctor);
		LocalDateTime start = LocalDateTime.now().plusDays(2).truncatedTo(ChronoUnit.MICROS);
		Slot slot = new Slot();
		slot.setDoctor(doctor);
		slot.setStartTime(start);
		slot.setEndTime(start.plusMinutes(30));
		slot = slotRepository.saveAndFlush(slot);

		assertThat(slot.getVersion()).isNotNull();
		assertThat(slotRepository.existsOverlappingSlot(doctor.getId(), start.plusMinutes(10), start.plusMinutes(40))).isTrue();
		assertThat(slotRepository.existsOverlappingSlot(doctor.getId(), start.plusMinutes(30), start.plusMinutes(60))).isFalse();
	}

	@Test
	void rejectsStaleSlotUpdatesUsingVersionColumn() {
		Doctor doctor = new Doctor();
		doctor.setUserId(22L);
		doctor.setFirstName("Test");
		doctor.setLastName("Doctor");
		doctor.setSpecialty("General");
		doctor.setEmail("test@example.test");
		doctor.setPhone("123");
		doctor = doctorRepository.saveAndFlush(doctor);
		Slot original = new Slot();
		original.setDoctor(doctor);
		original.setStartTime(LocalDateTime.now().plusDays(2));
		original.setEndTime(original.getStartTime().plusMinutes(30));
		original = slotRepository.saveAndFlush(original);
		entityManager.detach(original);
		Slot staleCopy = original;
		Slot currentCopy = slotRepository.findById(original.getId()).orElseThrow();
		currentCopy.setStatus(SlotStatus.RESERVED);
		slotRepository.saveAndFlush(currentCopy);
		staleCopy.setStatus(SlotStatus.RESERVED);

		Slot detachedCopy = staleCopy;
		assertThat(org.assertj.core.api.Assertions.catchThrowable(() -> slotRepository.saveAndFlush(detachedCopy)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
	}
}