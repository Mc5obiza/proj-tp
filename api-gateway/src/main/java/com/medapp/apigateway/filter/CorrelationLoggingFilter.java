package com.medapp.apigateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class CorrelationLoggingFilter implements GlobalFilter, Ordered {

	private static final Logger LOGGER = LoggerFactory.getLogger(CorrelationLoggingFilter.class);
	private static final String CORRELATION_ID = "X-Correlation-Id";
	private static final Pattern VALID_CORRELATION_ID = Pattern.compile("[A-Za-z0-9._-]{1,128}");

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		long startNanos = System.nanoTime();
		String correlationId = exchange.getRequest().getHeaders().getFirst(CORRELATION_ID);
		if (correlationId == null || !VALID_CORRELATION_ID.matcher(correlationId).matches()) {
			correlationId = UUID.randomUUID().toString();
		}

		String propagatedId = correlationId;
		ServerWebExchange correlatedExchange = exchange.mutate()
				.request(request -> request.headers(headers -> headers.set(CORRELATION_ID, propagatedId)))
				.build();
		correlatedExchange.getResponse().getHeaders().set(CORRELATION_ID, propagatedId);

		return chain.filter(correlatedExchange).doFinally(signal -> {
			int status = correlatedExchange.getResponse().getStatusCode() == null
					? signal == SignalType.ON_ERROR ? 500 : 200
					: correlatedExchange.getResponse().getStatusCode().value();
			long durationMillis = (System.nanoTime() - startNanos) / 1_000_000;
			LOGGER.info("method={} path={} status={} durationMs={} correlationId={}",
					exchange.getRequest().getMethod(), exchange.getRequest().getPath().value(),
					status, durationMillis, propagatedId);
		});
	}

	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}
}