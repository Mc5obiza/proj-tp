package com.medapp.doctorservice.common;

import jakarta.persistence.OptimisticLockException;
import java.util.Map;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
	@ExceptionHandler(ResourceNotFoundException.class)
	ResponseEntity<Map<String, String>> notFound(ResourceNotFoundException exception) {
		return response(HttpStatus.NOT_FOUND, exception.getMessage());
	}

	@ExceptionHandler({ConflictException.class, OptimisticLockingFailureException.class,
			ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
	ResponseEntity<Map<String, String>> conflict(Exception exception) {
		String message = exception instanceof ConflictException ? exception.getMessage() : "The resource was changed concurrently";
		return response(HttpStatus.CONFLICT, message);
	}

	@ExceptionHandler(ForbiddenOperationException.class)
	ResponseEntity<Map<String, String>> forbidden(ForbiddenOperationException exception) {
		return response(HttpStatus.FORBIDDEN, exception.getMessage());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException exception) {
		String message = exception.getBindingResult().getFieldErrors().stream()
				.findFirst().map(error -> error.getField() + " " + error.getDefaultMessage()).orElse("Invalid request");
		return response(HttpStatus.BAD_REQUEST, message);
	}

	@ExceptionHandler(IllegalArgumentException.class)
	ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException exception) {
		return response(HttpStatus.BAD_REQUEST, exception.getMessage());
	}

	private ResponseEntity<Map<String, String>> response(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(Map.of("error", message));
	}
}