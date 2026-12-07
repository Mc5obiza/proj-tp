package com.medapp.authservice.security;

import com.medapp.authservice.domain.User;
import com.medapp.authservice.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String email = User.normalizeEmail(username);
        return userRepository.findByEmail(email)
                .map(MedAppUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
}