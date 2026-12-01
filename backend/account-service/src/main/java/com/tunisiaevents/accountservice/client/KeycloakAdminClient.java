package com.tunisiaevents.accountservice.client;

import com.tunisiaevents.accountservice.entity.Role;
import com.tunisiaevents.accountservice.exception.DuplicateResourceException;
import com.tunisiaevents.accountservice.exception.KeycloakException;
import com.tunisiaevents.accountservice.security.ServiceTokenProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

// Client REST de l'API d'administration de Keycloak
@Slf4j
@Component
public class KeycloakAdminClient {

    private final RestClient restClient;
    private final ServiceTokenProvider tokens;
    private final String usersUrl;
    private final String rolesUrl;

    public KeycloakAdminClient(ServiceTokenProvider tokens,
                               @Value("${keycloak.server-url}") String serverUrl,
                               @Value("${keycloak.realm}") String realm) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
        this.tokens = tokens;
        String base = serverUrl + "/admin/realms/" + realm;
        this.usersUrl = base + "/users";
        this.rolesUrl = base + "/roles";
    }

    // Crée l'utilisateur, lui attribue son rôle, et retourne son identifiant Keycloak
    public String createUser(String email, String firstName, String lastName,
                             String password, Role role) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", email);
        body.put("email", email);
        body.put("firstName", firstName);
        body.put("lastName", lastName);
        body.put("enabled", true);
        body.put("emailVerified", true);
        body.put("credentials", List.of(Map.of(
                "type", "password", "value", password, "temporary", false)));

        String userId;
        try {
            ResponseEntity<Void> response = restClient.post()
                    .uri(usersUrl)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();

            URI location = response.getHeaders().getLocation();
            if (location == null) {
                throw new KeycloakException("Keycloak did not return the new user location");
            }
            String path = location.getPath();
            userId = path.substring(path.lastIndexOf('/') + 1);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 409) {
                throw new DuplicateResourceException("Email already in use");
            }
            log.error("Keycloak refused user creation: HTTP {}", e.getStatusCode().value());
            throw new KeycloakException("Keycloak refused the user creation");
        } catch (RestClientException e) {
            throw new KeycloakException("Keycloak is unreachable");
        }

        try {
            assignRealmRole(userId, role);
        } catch (RuntimeException e) {
            deleteUser(userId);   // pas d'utilisateur sans rôle
            throw e;
        }
        return userId;
    }

    public void deleteUser(String userId) {
        try {
            restClient.delete()
                    .uri(usersUrl + "/{id}", userId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() != 404) {
                log.warn("Could not delete Keycloak user {}: HTTP {}", userId, e.getStatusCode().value());
            }
        } catch (RestClientException e) {
            log.warn("Could not delete Keycloak user {}: {}", userId, e.getMessage());
        }
    }

    // Désactiver un utilisateur l'empêche de se connecter
    public void setEnabled(String userId, boolean enabled) {
        updateUser(userId, user -> user.put("enabled", enabled));
    }

    public void updateNames(String userId, String firstName, String lastName) {
        updateUser(userId, user -> {
            user.put("firstName", firstName);
            user.put("lastName", lastName);
        });
    }

    // ---------- méthodes privées ----------

    private void assignRealmRole(String userId, Role role) {
        try {
            Map<?, ?> roleRepresentation = restClient.get()
                    .uri(rolesUrl + "/{name}", role.name())
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(Map.class);

            restClient.post()
                    .uri(usersUrl + "/{id}/role-mappings/realm", userId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(roleRepresentation))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new KeycloakException("Could not assign the role " + role + " in Keycloak");
        }
    }

    // On relit l'utilisateur, on modifie les champs voulus, puis on renvoie l'objet complet
    @SuppressWarnings("unchecked")
    private void updateUser(String userId, Consumer<Map<String, Object>> change) {
        try {
            Map<String, Object> user = restClient.get()
                    .uri(usersUrl + "/{id}", userId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(Map.class);

            change.accept(user);

            restClient.put()
                    .uri(usersUrl + "/{id}", userId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(user)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new KeycloakException("Could not update the user in Keycloak");
        }
    }

    private String bearer() {
        return "Bearer " + tokens.getToken();
    }
}