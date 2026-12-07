package com.medapp.authservice.service;

import com.medapp.authservice.domain.Role;
import com.medapp.authservice.domain.User;
import com.medapp.authservice.dto.AuthResponse;
import com.medapp.authservice.dto.LoginRequest;
import com.medapp.authservice.dto.RegisterRequest;
import com.medapp.authservice.dto.UserResponse;
import com.medapp.authservice.exception.DuplicateEmailException;
import com.medapp.authservice.exception.InvalidCredentialsException;
import com.medapp.authservice.exception.InvalidRegistrationRoleException;
import com.medapp.authservice.repository.UserRepository;
import com.medapp.authservice.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService, 3_600_000);
    }

    @Test
    void registerStoresHashedPasswordAndReturnsSafeUserResponse() {
        RegisterRequest request = new RegisterRequest("Ada", "Lovelace", "ADA@example.com", "password123", Role.PATIENT);
        when(userRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("bcrypt-hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authService.register(request);

        assertEquals("ada@example.com", response.email());
        assertEquals(Role.PATIENT, response.role());
        verify(passwordEncoder).encode("password123");
        verify(userRepository).saveAndFlush(any(User.class));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Ada", "Lovelace", "ada@example.com", "password123", Role.PATIENT);
        when(userRepository.existsByEmail("ada@example.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> authService.register(request));
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerRejectsPublicAdminRole() {
        RegisterRequest request = new RegisterRequest("System", "Admin", "admin@example.com", "password123", Role.ADMIN);

        assertThrows(InvalidRegistrationRoleException.class, () -> authService.register(request));
        verify(userRepository, never()).existsByEmail(any());
    }

    @Test
    void loginReturnsBearerTokenForValidCredentials() {
        User user = new User("Ada", "Lovelace", "ada@example.com", "bcrypt-hash", Role.PATIENT);
        when(userRepository.findByEmail("ada@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "bcrypt-hash")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("signed-token");

        AuthResponse response = authService.login(new LoginRequest("ADA@example.com", "password123"));

        assertEquals("signed-token", response.token());
        assertEquals("Bearer", response.type());
        assertEquals(3600, response.expiresIn());
        assertEquals(Role.PATIENT, response.role());
    }

    @Test
    void loginRejectsInvalidCredentials() {
        when(userRepository.findByEmail("ada@example.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("ada@example.com", "wrong-password")));
    }
}