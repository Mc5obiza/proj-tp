package com.medapp.authservice.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medapp.authservice.AuthServiceApplication;
import com.medapp.authservice.domain.Role;
import com.medapp.authservice.dto.RegisterRequest;
import com.medapp.authservice.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = AuthServiceApplication.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:auth_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "eureka.client.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "jwt.secret=controller-test-secret-at-least-32-bytes-long",
        "auth.admin.email=controller-admin@example.test",
        "auth.admin.password=controller-admin-password"
})
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Test
    void registerReturnsCreatedUserWithoutPasswordAndLoginIssuesValidJwt() throws Exception {
        String email = uniqueEmail();
        String password = "patient-password-123";
        RegisterRequest registerRequest = new RegisterRequest("Grace", "Hopper", email, password, Role.MEDECIN);

        String registrationBody = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("MEDECIN"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        JsonNode registeredUser = objectMapper.readTree(registrationBody);

        String loginBody = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.role").value("MEDECIN"))
                .andExpect(jsonPath("$.token", not(emptyOrNullString())))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginBody).get("token").asText();

        org.junit.jupiter.api.Assertions.assertTrue(jwtService.isTokenValid(token));
        org.junit.jupiter.api.Assertions.assertEquals(registeredUser.get("id").asLong(), jwtService.extractUserId(token));
        org.junit.jupiter.api.Assertions.assertEquals(Role.MEDECIN, jwtService.extractRole(token));

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(registeredUser.get("id").asLong()))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void duplicateEmailReturnsConflict() throws Exception {
        String email = uniqueEmail();
        RegisterRequest request = new RegisterRequest("Grace", "Hopper", email, "patient-password-123", Role.PATIENT);
        String body = objectMapper.writeValueAsString(request);

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void publicRegistrationCannotCreateAdmin() throws Exception {
        RegisterRequest request = new RegisterRequest(
                "Grace", "Hopper", uniqueEmail(), "patient-password-123", Role.ADMIN
        );

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startupCreatesConfiguredAdminAccount() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"controller-admin@example.test\",\"password\":\"controller-admin-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void invalidInputAndCredentialsHaveExpectedStatuses() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"\",\"lastName\":\"Hopper\",\"email\":\"bad\",\"password\":\"short\",\"role\":\"PATIENT\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"missing@example.test\",\"password\":\"incorrect-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meRequiresValidAuthentication() throws Exception {
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required"));

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());
    }

    private String uniqueEmail() {
        return "patient-" + UUID.randomUUID() + "@example.test";
    }
}