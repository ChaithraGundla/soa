package com.epharma.gateway.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Simple gateway-level authentication: every /api/** call must carry the header X-API-KEY.
 * Requests are rejected here with 401 and never reach the microservices.
 */
@Component
public class ApiKeyAuthFilter implements GlobalFilter, Ordered {

    public static final String API_KEY_HEADER = "X-API-KEY";

    private final String apiKey;

    public ApiKeyAuthFilter(@Value("${gateway.api-key}") String apiKey) {
        this.apiKey = apiKey;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        boolean protectedPath = path.startsWith("/api/");
        boolean preflight = HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod());
        if (!protectedPath || preflight) {
            return chain.filter(exchange);
        }
        String provided = exchange.getRequest().getHeaders().getFirst(API_KEY_HEADER);
        if (apiKey.equals(provided)) {
            // do not forward the secret to internal services
            return chain.filter(exchange.mutate()
                    .request(r -> r.headers(h -> h.remove(API_KEY_HEADER)))
                    .build());
        }
        return reject(exchange.getResponse(), path, provided == null ? "Missing X-API-KEY header" : "Invalid API key");
    }

    private Mono<Void> reject(ServerHttpResponse response, String path, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String json = """
                {"timestamp":"%s","status":401,"error":"Unauthorized","message":"%s","path":"%s"}"""
                .formatted(Instant.now(), message, path);
        DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1; // right after LoggingFilter
    }
}
