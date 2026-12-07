package com.medapp.appointment.client;

import feign.RequestInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public class DoctorFeignConfiguration {
	@Bean
	RequestInterceptor authorizationHeaderInterceptor() {
		return requestTemplate -> {
			if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
				HttpServletRequest request = attributes.getRequest();
				String authorization = request.getHeader("Authorization");
				if (authorization != null && !authorization.isBlank()) {
					requestTemplate.header("Authorization", authorization);
				}
			}
		};
	}
}