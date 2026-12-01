package com.tunisiaevents.accountservice.security;

import com.tunisiaevents.accountservice.exception.KeycloakException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@Component
public class ServiceTokenProvider {

    private final RestClient restClient;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;

    private String token;
    private Instant expiresAt = Instant.EPOCH;

    public ServiceTokenProvider(@Value("${keycloak.server-url}") String serverUrl,
                                @Value("${keycloak.realm}") String realm,
                                @Value("${keycloak.admin-client-id}") String clientId,
                                @Value("${keycloak.admin-client-secret}") String clientSecret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
        this.tokenUrl = serverUrl + "/realms/" + realm + "/protocol/openid-connect/token";
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public synchronized String getToken() {
        if (token == null || Instant.now().isAfter(expiresAt.minusSeconds(30))) {
            refresh();
        }
        return token;
    }

    private void refresh() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);

        try {
            Map<?, ?> response = restClient.post()
                    .uri(tokenUrl)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);

            if (response == null || response.get("access_token") == null) {
                throw new KeycloakException("Keycloak did not return an access token");
            }
            token = (String) response.get("access_token");
            long expiresIn = response.get("expires_in") instanceof Number n ? n.longValue() : 60;
            expiresAt = Instant.now().plusSeconds(expiresIn);
        } catch (RestClientException e) {
            throw new KeycloakException("Keycloak is unreachable or refused the service credentials");
        }
    }
}