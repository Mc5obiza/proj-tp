package com.medapp.doctorservice.common;

public class ConflictException extends RuntimeException {
	public ConflictException(String message) {
		super(message);
	}
}