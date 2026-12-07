package com.medapp.authservice.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET = "jwt-service-test-secret-at-least-32-bytes";
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET, 3_600_000);
    }

    @Test
    void rejectsMalformedToken() {
        assertFalse(jwtService.isTokenValid("not-a-jwt"));
    }

    @Test
    void rejectsExpiredToken() {
        Date now = new Date();
        String expiredToken = Jwts.builder()
                .subject("patient@example.test")
                .claim("userId", 1L)
                .claim("role", "PATIENT")
                .issuedAt(new Date(now.getTime() - 10_000))
                .expiration(new Date(now.getTime() - 1_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtService.isTokenValid(expiredToken));
    }

    @Test
    void requiresAnHs256CompatibleSecret() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("too-short", 3_600_000));
    }
}