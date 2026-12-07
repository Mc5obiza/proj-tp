package com.medapp.doctorservice.doctor;

import com.medapp.doctorservice.slot.SlotResponse;
import com.medapp.doctorservice.slot.SlotRequest;
import com.medapp.doctorservice.slot.SlotService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/doctors")
public class DoctorController {
	private final DoctorService doctorService;
	private final SlotService slotService;

	public DoctorController(DoctorService doctorService, SlotService slotService) {
		this.doctorService = doctorService;
		this.slotService = slotService;
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	@ResponseStatus(HttpStatus.CREATED)
	public DoctorResponse create(@Valid @RequestBody DoctorRequest request) {
		return doctorService.create(request);
	}

	@GetMapping
	public Page<DoctorResponse> list(@RequestParam(required = false) String specialty,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return doctorService.findAll(specialty, page, size);
	}

	@GetMapping("/{id}")
	public DoctorResponse get(@PathVariable Long id) {
		return doctorService.get(id);
	}

	@GetMapping("/me")
	@PreAuthorize("hasRole('MEDECIN')")
	public DoctorResponse getCurrentDoctor(@AuthenticationPrincipal Jwt jwt) {
		return doctorService.getByUserId(userId(jwt));
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public DoctorResponse update(@PathVariable Long id, @Valid @RequestBody DoctorRequest request) {
		return doctorService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long id) {
		doctorService.delete(id);
	}

	@PostMapping("/{id}/slots")
	@PreAuthorize("hasAnyRole('MEDECIN', 'ADMIN')")
	@ResponseStatus(HttpStatus.CREATED)
	public SlotResponse createSlot(@PathVariable Long id, @Valid @RequestBody SlotRequest request,
			Authentication authentication) {
		JwtAuthenticationToken token = (JwtAuthenticationToken) authentication;
		Long userId = userId(token.getToken());
		boolean administrator = token.getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
		return slotService.create(id, request, userId, administrator);
	}

	@GetMapping("/{id}/availability")
	public List<SlotResponse> availability(@PathVariable Long id, @RequestParam LocalDate date) {
		return slotService.availability(id, date);
	}

	private Long userId(Jwt jwt) {
		Object claim = jwt.getClaim("userId");
		if (claim == null || claim.toString().isBlank()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "JWT must contain userId");
		}
		try {
			return Long.valueOf(claim.toString());
		} catch (NumberFormatException exception) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "JWT userId must be numeric");
		}
	}
}