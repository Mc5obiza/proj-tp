package com.medapp.apigateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import reactor.core.publisher.Mono;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.springframework.core.convert.converter.Converter;

@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfiguration {

	@Bean
	ReactiveJwtDecoder jwtDecoder(@Value("${jwt.secret}") String jwtSecret) {
		byte[] secret = jwtSecret.getBytes(StandardCharsets.UTF_8);
		if (secret.length < 32) {
			throw new IllegalArgumentException("JWT_SECRET must contain at least 32 UTF-8 bytes");
		}
		return NimbusReactiveJwtDecoder.withSecretKey(new SecretKeySpec(secret, "HmacSHA256"))
				.macAlgorithm(MacAlgorithm.HS256)
				.build();
	}

	@Bean
	Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtAuthenticationConverter() {
		return jwt -> {
			String role = jwt.getClaimAsString("role");
			List<SimpleGrantedAuthority> authorities = role == null || role.isBlank()
					? List.of()
					: List.of(new SimpleGrantedAuthority(role.startsWith("ROLE_") ? role : "ROLE_" + role));
			return Mono.just((AbstractAuthenticationToken) new JwtAuthenticationToken(jwt, authorities));
		};
	}

	@Bean
	SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
			Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtAuthenticationConverter,
			ServerAuthenticationEntryPoint authenticationEntryPoint,
			ServerAccessDeniedHandler accessDeniedHandler) {
		return http
				.csrf(ServerHttpSecurity.CsrfSpec::disable)
				.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
				.formLogin(ServerHttpSecurity.FormLoginSpec::disable)
				.exceptionHandling(exceptionHandling -> exceptionHandling
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				.authorizeExchange(authorize -> authorize
						.pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
						.pathMatchers("/", "/index.html", "/ui/**", "/auth/register", "/auth/login", "/actuator/health",
								"/auth/v3/api-docs", "/auth/v3/api-docs/**", "/auth/swagger-ui/**", "/auth/swagger-ui.html",
								"/doctors/v3/api-docs", "/doctors/v3/api-docs/**", "/doctors/swagger-ui/**", "/doctors/swagger-ui.html",
								"/appointments/v3/api-docs", "/appointments/v3/api-docs/**", "/appointments/swagger-ui/**", "/appointments/swagger-ui.html",
								"/notifications/v3/api-docs", "/notifications/v3/api-docs/**", "/notifications/swagger-ui/**", "/notifications/swagger-ui.html")
						.permitAll()
						.pathMatchers(HttpMethod.DELETE, "/doctors/**").hasRole("ADMIN")
						.pathMatchers(HttpMethod.POST, "/doctors/**").hasAnyRole("ADMIN", "MEDECIN")
						.pathMatchers(HttpMethod.PUT, "/doctors/**").hasAnyRole("ADMIN", "MEDECIN")
						.pathMatchers("/appointments/**").hasAnyRole("PATIENT", "MEDECIN", "ADMIN")
						.anyExchange().authenticated())
				.oauth2ResourceServer(resourceServer -> resourceServer
						.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
				.build();
	}

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE)
	WebFilter corsWebFilter() {
		List<String> allowedOrigins = List.of("http://localhost:4200", "http://localhost:3000");
		List<String> allowedMethods = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
		return (exchange, chain) -> {
			String origin = exchange.getRequest().getHeaders().getFirst(HttpHeaders.ORIGIN);
			if (origin == null || !allowedOrigins.contains(origin)) {
				if (isPreflight(exchange)) {
					exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
					return Mono.empty();
				}
				return chain.filter(exchange);
			}

			var requestHeaders = exchange.getRequest().getHeaders();
			var responseHeaders = exchange.getResponse().getHeaders();
			responseHeaders.set(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
			responseHeaders.set(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
			responseHeaders.setAccessControlExposeHeaders(List.of("X-Correlation-Id"));
			responseHeaders.add(HttpHeaders.VARY, HttpHeaders.ORIGIN);
			if (isPreflight(exchange)) {
				String requestedMethod = requestHeaders.getFirst(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD);
				if (!allowedMethods.contains(requestedMethod)) {
					exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
					return Mono.empty();
				}
				responseHeaders.setAccessControlAllowMethods(allowedMethods.stream().map(HttpMethod::valueOf).toList());
				String requestedHeaders = requestHeaders.getFirst(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS);
				responseHeaders.setAccessControlAllowHeaders(requestedHeaders == null
						? List.of("*")
						: List.of(requestedHeaders.split("\\s*,\\s*")));
				responseHeaders.add(HttpHeaders.VARY, HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD);
				responseHeaders.add(HttpHeaders.VARY, HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS);
				exchange.getResponse().setStatusCode(HttpStatus.OK);
				return Mono.empty();
			}
			return chain.filter(exchange);
		};
	}

	private static boolean isPreflight(ServerWebExchange exchange) {
		return HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())
				&& exchange.getRequest().getHeaders().containsKey(HttpHeaders.ORIGIN)
				&& exchange.getRequest().getHeaders().containsKey(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD);
	}

	@Bean
	ServerAuthenticationEntryPoint authenticationEntryPoint(ObjectMapper objectMapper) {
		return (exchange, exception) -> writeError(exchange, objectMapper, HttpStatus.UNAUTHORIZED,
				"Authentication is required");
	}

	@Bean
	ServerAccessDeniedHandler accessDeniedHandler(ObjectMapper objectMapper) {
		return (exchange, exception) -> writeError(exchange, objectMapper, HttpStatus.FORBIDDEN,
				"Access is denied");
	}

	private static Mono<Void> writeError(ServerWebExchange exchange, ObjectMapper objectMapper,
			HttpStatus status, String message) {
		exchange.getResponse().setStatusCode(status);
		exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
		Map<String, Object> body = Map.of(
				"status", status.value(),
				"error", status.getReasonPhrase(),
				"message", message,
				"path", exchange.getRequest().getPath().value());
		try {
			byte[] bytes = objectMapper.writeValueAsBytes(body);
			return exchange.getResponse().writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
		} catch (Exception exception) {
			return Mono.error(exception);
		}
	}
}