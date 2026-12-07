package com.medapp.authservice.config;

import com.medapp.authservice.domain.Role;
import com.medapp.authservice.domain.User;
import com.medapp.authservice.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminBootstrapConfiguration {

    @Bean
    CommandLineRunner createInitialAdmin(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${auth.admin.email}") String email,
            @Value("${auth.admin.password}") String password,
            @Value("${auth.admin.first-name}") String firstName,
            @Value("${auth.admin.last-name}") String lastName
    ) {
        return args -> {
            String normalizedEmail = User.normalizeEmail(email);
            if (!userRepository.existsByEmail(normalizedEmail)) {
                userRepository.saveAndFlush(new User(
                        firstName,
                        lastName,
                        normalizedEmail,
                        passwordEncoder.encode(password),
                        Role.ADMIN
                ));
            }
        };
    }
}