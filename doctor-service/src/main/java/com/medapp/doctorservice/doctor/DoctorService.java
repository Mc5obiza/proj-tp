package com.medapp.doctorservice.doctor;

import com.medapp.doctorservice.common.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DoctorService {
	private final DoctorRepository doctorRepository;

	public DoctorService(DoctorRepository doctorRepository) {
		this.doctorRepository = doctorRepository;
	}

	@Transactional
	public DoctorResponse create(DoctorRequest request) {
		Doctor doctor = new Doctor();
		apply(doctor, request);
		return DoctorResponse.from(doctorRepository.save(doctor));
	}

	@Transactional(readOnly = true)
	public Page<DoctorResponse> findAll(String specialty, int page, int size) {
		if (page < 0 || size < 1) {
			throw new IllegalArgumentException("Page must be non-negative and size must be positive");
		}
		PageRequest pageable = PageRequest.of(page, Math.min(size, 100));
		Page<Doctor> doctors = specialty == null || specialty.isBlank()
				? doctorRepository.findAllByActiveTrue(pageable)
				: doctorRepository.findAllBySpecialtyIgnoreCaseAndActiveTrue(specialty.trim(), pageable);
		return doctors.map(DoctorResponse::from);
	}

	@Transactional(readOnly = true)
	public DoctorResponse get(Long id) {
		return DoctorResponse.from(findActive(id));
	}

	@Transactional(readOnly = true)
	public DoctorResponse getByUserId(Long userId) {
		return DoctorResponse.from(doctorRepository.findByUserIdAndActiveTrue(userId)
				.orElseThrow(() -> new ResourceNotFoundException("No active doctor profile is linked to this account")));
	}

	@Transactional
	public DoctorResponse update(Long id, DoctorRequest request) {
		Doctor doctor = findActive(id);
		apply(doctor, request);
		return DoctorResponse.from(doctorRepository.save(doctor));
	}

	@Transactional
	public void delete(Long id) {
		Doctor doctor = findActive(id);
		doctor.setActive(false);
	}

	private Doctor findActive(Long id) {
		return doctorRepository.findById(id).filter(Doctor::isActive)
				.orElseThrow(() -> new ResourceNotFoundException("Doctor " + id + " was not found"));
	}

	private void apply(Doctor doctor, DoctorRequest request) {
		doctor.setUserId(request.userId());
		doctor.setFirstName(request.firstName().trim());
		doctor.setLastName(request.lastName().trim());
		doctor.setSpecialty(request.specialty().trim());
		doctor.setEmail(request.email().trim());
		doctor.setPhone(request.phone().trim());
		doctor.setActive(true);
	}
}