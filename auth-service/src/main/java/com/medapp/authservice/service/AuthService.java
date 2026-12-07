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
import com.medapp.authservice.exception.UserNotFoundException;
import com.medapp.authservice.repository.UserRepository;
import com.medapp.authservice.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final long expirationMs;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${jwt.expiration-ms:3600000}") long expirationMs
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.expirationMs = expirationMs;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new InvalidRegistrationRoleException();
        }

        String email = User.normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException();
        }

        User user = new User(
                request.firstName().trim(),
                request.lastName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                request.role()
        );
        return UserMapper.toResponse(userRepository.saveAndFlush(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = User.normalizeEmail(request.email());
        User user = userRepository.findByEmail(email)
                .filter(account -> passwordEncoder.matches(request.password(), account.getPassword()))
                .orElseThrow(InvalidCredentialsException::new);
        return new AuthResponse(jwtService.generateToken(user), "Bearer", expirationMs / 1000, user.getRole());
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        return userRepository.findById(id)
                .map(UserMapper::toResponse)
                .orElseThrow(UserNotFoundException::new);
    }
}