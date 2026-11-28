package com.epharma.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Runs first on every request: assigns a correlation id (propagated downstream and returned to the client)
 * and logs method, path, target route, status and latency.
 */
@Component
public class LoggingFilter implements GlobalFilter, Ordered {

    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    private static final Logger log = LoggerFactory.getLogger(LoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long start = System.currentTimeMillis();
        String incoming = exchange.getRequest().getHeaders().getFirst(CORRELATION_HEADER);
        String correlationId = incoming != null ? incoming : UUID.randomUUID().toString();

        ServerHttpRequest request = exchange.getRequest().mutate()
                .header(CORRELATION_HEADER, correlationId)
                .build();
        ServerWebExchange mutated = exchange.mutate().request(request).build();
        mutated.getResponse().getHeaders().set(CORRELATION_HEADER, correlationId);

        return chain.filter(mutated).doFinally(signal -> {
            Route route = mutated.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
            log.info("[{}] {} {} -> route={} status={} {}ms",
                    correlationId,
                    request.getMethod(),
                    request.getURI().getRawPath(),
                    route != null ? route.getId() : "-",
                    mutated.getResponse().getStatusCode(),
                    System.currentTimeMillis() - start);
        });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
