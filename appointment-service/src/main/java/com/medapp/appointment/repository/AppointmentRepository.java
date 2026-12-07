package com.medapp.appointment.repository;

import com.medapp.appointment.domain.Appointment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
	List<Appointment> findAllByPatientIdOrderByStartTimeAsc(String patientId);

	List<Appointment> findAllByDoctorIdOrderByStartTimeAsc(Long doctorId);
}