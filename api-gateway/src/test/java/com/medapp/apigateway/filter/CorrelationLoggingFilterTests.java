package com.medapp.apigateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationLoggingFilterTests {

	private static final String CORRELATION_ID = "X-Correlation-Id";
	private final CorrelationLoggingFilter filter = new CorrelationLoggingFilter();

	@Test
	void propagatesCorrelationIdAndAuthorizationHeader() {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/appointments/1")
				.header(CORRELATION_ID, "request-123")
				.header(HttpHeaders.AUTHORIZATION, "Bearer sample-token")
				.build());
		AtomicReference<ServerWebExchange> downstreamExchange = new AtomicReference<>();

		filter.filter(exchange, downstream -> {
			downstreamExchange.set(downstream);
			return Mono.empty();
		}).block();

		assertThat(downstreamExchange.get().getRequest().getHeaders().getFirst(CORRELATION_ID))
				.isEqualTo("request-123");
		assertThat(downstreamExchange.get().getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
				.isEqualTo("Bearer sample-token");
		assertThat(exchange.getResponse().getHeaders().getFirst(CORRELATION_ID)).isEqualTo("request-123");
	}

	@Test
	void generatesCorrelationIdWhenHeaderIsMissing() {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/appointments/1").build());
		AtomicReference<ServerWebExchange> downstreamExchange = new AtomicReference<>();

		filter.filter(exchange, downstream -> {
			downstreamExchange.set(downstream);
			return Mono.empty();
		}).block();

		String correlationId = downstreamExchange.get().getRequest().getHeaders().getFirst(CORRELATION_ID);
		assertThat(correlationId).isNotBlank();
		assertThat(exchange.getResponse().getHeaders().getFirst(CORRELATION_ID)).isEqualTo(correlationId);
	}
}