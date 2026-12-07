package com.medapp.doctorservice.doctor;

import com.medapp.doctorservice.slot.Slot;
import com.medapp.doctorservice.slot.SlotRepository;
import com.medapp.doctorservice.slot.SlotStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InitialDataConfiguration {
	@Bean
	CommandLineRunner seedDoctors(DoctorRepository doctorRepository, SlotRepository slotRepository) {
		return args -> {
			if (doctorRepository.count() != 0) {
				return;
			}
			List<Doctor> doctors = List.of(
				doctor(101L, "Amira", "Ben Salem", "Cardiology", "amira.bensalem@example.test", "+21620000001"),
				doctor(102L, "Youssef", "Trabelsi", "Dermatology", "youssef.trabelsi@example.test", "+21620000002"),
				doctor(103L, "Meriem", "Gharbi", "Pediatrics", "meriem.gharbi@example.test", "+21620000003"));
			doctorRepository.saveAll(doctors);
			LocalDateTime firstStart = LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);
			for (Doctor doctor : doctors) {
				for (int index = 0; index < 3; index++) {
					Slot slot = new Slot();
					slot.setDoctor(doctor);
					slot.setStartTime(firstStart.plusDays(index).plusHours(doctor.getUserId() - 101));
					slot.setEndTime(firstStart.plusDays(index).plusHours(doctor.getUserId() - 101).plusMinutes(30));
					slot.setStatus(SlotStatus.AVAILABLE);
					slotRepository.save(slot);
				}
			}
		};
	}

	private Doctor doctor(Long userId, String firstName, String lastName, String specialty, String email, String phone) {
		Doctor doctor = new Doctor();
		doctor.setUserId(userId);
		doctor.setFirstName(firstName);
		doctor.setLastName(lastName);
		doctor.setSpecialty(specialty);
		doctor.setEmail(email);
		doctor.setPhone(phone);
		return doctor;
	}
}