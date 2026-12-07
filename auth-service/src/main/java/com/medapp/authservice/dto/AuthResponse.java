package com.medapp.authservice.dto;

import com.medapp.authservice.domain.Role;

public record AuthResponse(String token, String type, long expiresIn, Role role) {
}