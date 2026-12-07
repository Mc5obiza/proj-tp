package com.medapp.doctorservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:doctor-service-test;DB_CLOSE_DELAY=-1",
		"eureka.client.enabled=false",
		"jwt.secret=test-jwt-secret-that-is-at-least-thirty-two-bytes"
})
class DoctorServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
