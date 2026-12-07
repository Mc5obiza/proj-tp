package tn.dev.appointment_service;

import com.medapp.appointment.AppointmentServiceApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(classes = AppointmentServiceApplication.class, properties = {
		"spring.datasource.url=jdbc:h2:mem:application-test;DB_CLOSE_DELAY=-1",
		"eureka.client.enabled=false",
		"spring.cloud.openfeign.circuitbreaker.enabled=true"
})
class AppointmentServiceApplicationTests {
	@Test
	void contextLoads() {
	}
}
