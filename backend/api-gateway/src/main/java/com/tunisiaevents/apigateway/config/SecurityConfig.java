package com.tunisiaevents.apigateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Première barrière de sécurité : la Gateway vérifie le jeton Keycloak (signature, expiration,
 * émetteur) et les grands espaces par rôle. Chaque service revérifie ensuite ses propres règles.
 * Le jeton est transmis tel quel aux services (en-tête Authorization).
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain filterChain(ServerHttpSecurity http) {
        http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(auth -> auth
                        // pré-requêtes CORS du navigateur (traitées par globalcors)
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        // supervision et réponses de secours du circuit breaker
                        .pathMatchers("/actuator/**", "/fallback/**").permitAll()
                        // routes internes entre services : jamais exposées à l'extérieur
                        .pathMatchers("/internal/**", "/api/internal/**").denyAll()
                         .pathMatchers("/eureka-server/**", "/config-service/**").denyAll()
                        .pathMatchers(HttpMethod.GET, "/event-service/api/events/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/registration-service/api/registrations/event/*/count").permitAll()
                        .pathMatchers("/*/api/admin/**").hasRole("ADMIN")
                        .pathMatchers("/*/api/organizers/**").hasRole("ORGANIZER")
                        // ---- routes publiques ----
                        .pathMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/events/**").permitAll()
                        .pathMatchers(HttpMethod.POST, "/api/events/images/logo").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/profiles/organizers/*").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/registrations/event/*/count").permitAll()

                        // ---- espaces réservés par rôle ----
                        .pathMatchers("/api/admin/**").hasRole("ADMIN")
                        .pathMatchers("/api/organizers/**").hasRole("ORGANIZER")

                        // tout le reste : jeton valide obligatoire
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakConverter())));
        return http.build();
    }

    // Keycloak place les rôles dans realm_access.roles : on les transforme en ROLE_ADMIN, ROLE_ORGANIZER, ROLE_USER
    private Converter<Jwt, Mono<AbstractAuthenticationToken>> keycloakConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setPrincipalClaimName("preferred_username");
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> realmAccess = jwt.getClaim("realm_access");
            Collection<GrantedAuthority> authorities = new ArrayList<>();
            if (realmAccess != null && realmAccess.get("roles") instanceof List<?> roles) {
                roles.forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
            }
            return authorities;
        });
        return new ReactiveJwtAuthenticationConverterAdapter(converter);
    }
}
