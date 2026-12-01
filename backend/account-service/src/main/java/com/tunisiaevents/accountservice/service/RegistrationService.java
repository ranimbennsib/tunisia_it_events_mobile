package com.tunisiaevents.accountservice.service;

import com.tunisiaevents.accountservice.client.KeycloakAdminClient;
import com.tunisiaevents.accountservice.client.ProfileClient;
import com.tunisiaevents.accountservice.client.ProfilePayload;
import com.tunisiaevents.accountservice.dto.AccountResponse;
import com.tunisiaevents.accountservice.dto.RegisterRequest;
import com.tunisiaevents.accountservice.entity.Account;
import com.tunisiaevents.accountservice.entity.Role;
import com.tunisiaevents.accountservice.exception.DuplicateResourceException;
import com.tunisiaevents.accountservice.exception.InvalidRegistrationException;
import com.tunisiaevents.accountservice.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final AccountRepository accountRepository;
    private final KeycloakAdminClient keycloak;
    private final ProfileClient profileClient;

    // Pas de @Transactional : on ne garde pas une transaction ouverte pendant des appels HTTP.
    public AccountResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new InvalidRegistrationException("An admin account cannot be created by registration");
        }

        String email = request.email().trim().toLowerCase();
        if (accountRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email already in use");
        }
        if (accountRepository.existsByPhoneNumber(request.phoneNumber())) {
            throw new DuplicateResourceException("Phone number already in use");
        }

        // 1. utilisateur Keycloak (mot de passe + rôle)
        String keycloakId = keycloak.createUser(
                email, request.firstName(), request.lastName(), request.password(), request.role());

        // 2. compte local
        Account saved;
        try {
            Account account = new Account();
            account.setKeycloakId(keycloakId);
            account.setLastName(request.lastName());
            account.setFirstName(request.firstName());
            account.setEmail(email);
            account.setPhoneNumber(request.phoneNumber());
            account.setRole(request.role());
            saved = accountRepository.save(account);
        } catch (RuntimeException e) {
            keycloak.deleteUser(keycloakId);
            throw e;
        }

        // 3. profil (appel Feign + circuit breaker)
        try {
            profileClient.createProfile(
                    ProfilePayload.of(saved.getId(), saved.getRole(), request.profile()));
        } catch (RuntimeException e) {
            // compensation : pas de compte sans profil
            accountRepository.deleteById(saved.getId());
            keycloak.deleteUser(keycloakId);
            try {
                profileClient.deleteProfile(saved.getId());
            } catch (RuntimeException ignored) {
                log.warn("Could not delete profile of account {} during rollback", saved.getId());
            }
            throw e;
        }

        return AccountResponse.from(saved);
    }
}