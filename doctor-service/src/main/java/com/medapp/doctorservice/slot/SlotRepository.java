package com.medapp.doctorservice.slot;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SlotRepository extends JpaRepository<Slot, Long> {
	@Query("select (count(s) > 0) from Slot s where s.doctor.id = :doctorId "
			+ "and s.startTime < :endTime and s.endTime > :startTime")
	boolean existsOverlappingSlot(@Param("doctorId") Long doctorId,
			@Param("startTime") LocalDateTime startTime,
			@Param("endTime") LocalDateTime endTime);

	@Query("select s from Slot s where s.doctor.id = :doctorId and s.doctor.active = true "
			+ "and s.status = :status and s.startTime >= :from and s.startTime < :to "
			+ "order by s.startTime")
	List<Slot> findAvailability(@Param("doctorId") Long doctorId,
			@Param("status") SlotStatus status,
			@Param("from") LocalDateTime from,
			@Param("to") LocalDateTime to);

	@Query("select s from Slot s join fetch s.doctor where s.id = :id")
	Optional<Slot> findByIdWithDoctor(@Param("id") Long id);
}