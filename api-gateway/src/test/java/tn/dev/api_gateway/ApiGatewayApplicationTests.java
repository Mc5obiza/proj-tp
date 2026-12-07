package com.medapp.apigateway;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Instant;
import java.util.Date;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = RANDOM_PORT, properties = {
		"eureka.client.enabled=false",
		"spring.cloud.discovery.enabled=false",
		"jwt.secret=medapp-gateway-test-secret-key-32-characters"
})
@AutoConfigureWebTestClient
class ApiGatewayApplicationTests {

	private static final String SECRET = "medapp-gateway-test-secret-key-32-characters";

	@Autowired
	private WebTestClient webTestClient;

	@Test
	void healthEndpointIsPublic() {
		webTestClient.get()
				.uri("/actuator/health")
				.exchange()
				.expectStatus().isOk();
	}

	@Test
	void browserInterfaceAndAssetsArePublic() {
		webTestClient.get()
				.uri("/")
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class).value(body -> assertThat(body).contains("/ui/index.html"));

		webTestClient.get()
				.uri("/ui/index.html")
				.exchange()
				.expectStatus().isOk()
				.expectHeader().contentTypeCompatibleWith(MediaType.TEXT_HTML)
				.expectBody(String.class).value(body -> assertThat(body).contains("Welcome to MedApp"));

		webTestClient.get()
				.uri("/ui/app.js")
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class).value(body -> assertThat(body).contains("use strict"));
	}

	@Test
	void appointmentsRequireAuthentication() {
		webTestClient.get()
				.uri("/appointments/test")
				.exchange()
				.expectStatus().isUnauthorized()
				.expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
				.expectBody()
				.jsonPath("$.status").isEqualTo(401)
				.jsonPath("$.error").isEqualTo("Unauthorized");
	}

	@Test
	void validPatientTokenPassesGatewayAuthorization() throws Exception {
		webTestClient.get()
				.uri("/appointments/test")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token("PATIENT"))
				.exchange()
				.expectStatus().is5xxServerError();
	}

	@Test
	void invalidTokenIsUnauthorized() {
		webTestClient.get()
				.uri("/appointments/test")
				.header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
				.exchange()
				.expectStatus().isUnauthorized();
	}

	@Test
	void onlyAdminsCanDeleteDoctors() throws Exception {
		webTestClient.method(HttpMethod.DELETE)
				.uri("/doctors/42")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token("MEDECIN"))
				.exchange()
				.expectStatus().isForbidden()
				.expectBody()
				.jsonPath("$.status").isEqualTo(403)
				.jsonPath("$.error").isEqualTo("Forbidden");
	}

	@Test
	void corsAllowsConfiguredFrontendOrigins() {
		webTestClient.options()
				.uri("/auth/login")
				.header(HttpHeaders.ORIGIN, "http://localhost:4200")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.exchange()
				.expectStatus().is2xxSuccessful()
				.expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200");
	}

	private String token(String role) throws Exception {
		Instant now = Instant.now();
		JWTClaimsSet claims = new JWTClaimsSet.Builder()
				.subject("patient@example.com")
				.claim("userId", 1L)
				.claim("role", role)
				.issueTime(Date.from(now))
				.expirationTime(Date.from(now.plusSeconds(3600)))
				.build();
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		jwt.sign(new MACSigner(SECRET.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		return jwt.serialize();
	}
}
