package com.tunisiaevents.apigateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR;

/**
 * Filtre global : ajoute un identifiant X-Request-Id (transmis au service et renvoyé au client)
 * et journalise chaque requête routée : méthode, chemin, route choisie, statut et durée.
 */
@Component
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    public static final String REQUEST_ID = "X-Request-Id";
    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String requestId = exchange.getRequest().getHeaders().getFirst(REQUEST_ID);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }
        final String id = requestId;

        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(h -> h.set(REQUEST_ID, id))
                .build();
        exchange.getResponse().getHeaders().set(REQUEST_ID, id);

        long start = System.currentTimeMillis();
        return chain.filter(exchange.mutate().request(request).build())
                .doFinally(signal -> {
                    Route route = exchange.getAttribute(GATEWAY_ROUTE_ATTR);
                    log.info("{} {} -> {} : {} ({} ms) [{}]",
                            request.getMethod(),
                            request.getPath().value(),
                            route == null ? "aucune route" : route.getId(),
                            exchange.getResponse().getStatusCode(),
                            System.currentTimeMillis() - start,
                            id);
                });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
