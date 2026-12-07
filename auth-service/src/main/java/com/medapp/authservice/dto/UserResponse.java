package com.medapp.authservice.dto;

import com.medapp.authservice.domain.Role;

import java.time.Instant;

public record UserResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        Role role,
        Instant createdAt
) {
}