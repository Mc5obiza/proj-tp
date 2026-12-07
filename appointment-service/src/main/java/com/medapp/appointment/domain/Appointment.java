package com.medapp.appointment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "appointments")
@Getter
@Setter
@NoArgsConstructor
public class Appointment {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String patientId;

	@Column(nullable = false)
	private String patientEmail;

	@Column(nullable = false)
	private Long doctorId;

	@Column(nullable = false)
	private Long slotId;

	@Column(nullable = false)
	private LocalDateTime startTime;

	@Column(nullable = false)
	private LocalDateTime endTime;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private AppointmentStatus status;

	@Column(length = 1000)
	private String reason;

	@Column(length = 4000)
	private String doctorNote;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	public Appointment(String patientId, String patientEmail, Long doctorId, Long slotId,
			LocalDateTime startTime, LocalDateTime endTime, String reason, Instant createdAt) {
		this.patientId = patientId;
		this.patientEmail = patientEmail;
		this.doctorId = doctorId;
		this.slotId = slotId;
		this.startTime = startTime;
		this.endTime = endTime;
		this.reason = reason;
		this.createdAt = createdAt;
		this.status = AppointmentStatus.CONFIRMED;
	}
}