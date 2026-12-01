package com.tunisiaevents.accountservice.service;

import com.tunisiaevents.accountservice.client.KeycloakAdminClient;
import com.tunisiaevents.accountservice.dto.AccountResponse;
import com.tunisiaevents.accountservice.dto.PageResponse;
import com.tunisiaevents.accountservice.dto.UpdateAccountRequest;
import com.tunisiaevents.accountservice.entity.Account;
import com.tunisiaevents.accountservice.entity.AccountStatus;
import com.tunisiaevents.accountservice.entity.Role;
import com.tunisiaevents.accountservice.exception.DuplicateResourceException;
import com.tunisiaevents.accountservice.exception.OperationNotAllowedException;
import com.tunisiaevents.accountservice.exception.ResourceNotFoundException;
import com.tunisiaevents.accountservice.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final KeycloakAdminClient keycloak;

    // Compte de l'utilisateur connecté ; créé à partir du jeton s'il n'existe pas encore
    @Transactional
    public Account currentAccount(Jwt jwt) {
        return accountRepository.findByKeycloakId(jwt.getSubject())
                .orElseGet(() -> provision(jwt));
    }

    @Transactional(readOnly = true)
    public AccountResponse getById(Long id) {
        return AccountResponse.from(findOrThrow(id));
    }

    @Transactional
    public AccountResponse update(Jwt jwt, UpdateAccountRequest request) {
        Account account = currentAccount(jwt);

        boolean phoneChanged = !request.phoneNumber().equals(account.getPhoneNumber());
        if (phoneChanged && accountRepository.existsByPhoneNumber(request.phoneNumber())) {
            throw new DuplicateResourceException("Phone number already in use");
        }

        keycloak.updateNames(account.getKeycloakId(), request.firstName(), request.lastName());

        account.setLastName(request.lastName());
        account.setFirstName(request.firstName());
        account.setPhoneNumber(request.phoneNumber());
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> search(Role role, AccountStatus status,
                                                String search, int page, int size) {
        String term = search == null ? "" : search.trim();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("createdAt").descending());

        return PageResponse.from(
                accountRepository.search(role, status, term, pageable),
                AccountResponse::from);
    }

    @Transactional
    public AccountResponse updateStatus(Long adminId, Long targetId, AccountStatus status) {
        if (adminId.equals(targetId)) {
            throw new OperationNotAllowedException("You cannot change the status of your own account");
        }

        Account target = findOrThrow(targetId);
        if (target.getRole() == Role.ADMIN) {
            throw new OperationNotAllowedException("The status of an admin account cannot be changed");
        }

        // un compte non actif ne peut plus se connecter dans Keycloak
        keycloak.setEnabled(target.getKeycloakId(), status == AccountStatus.ACTIVE);

        target.setAccountStatus(status);
        return AccountResponse.from(accountRepository.save(target));
    }

    // ---------- méthodes privées ----------

    private Account provision(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email == null || email.isBlank()) {
            throw new OperationNotAllowedException("The token has no email claim");
        }
        Account account = new Account();
        account.setKeycloakId(jwt.getSubject());
        account.setEmail(email.trim().toLowerCase());
        account.setFirstName(valueOrDash(jwt.getClaimAsString("given_name")));
        account.setLastName(valueOrDash(jwt.getClaimAsString("family_name")));
        account.setRole(roleFrom(jwt));
        return accountRepository.save(account);
    }

    private Role roleFrom(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
        List<?> roles = (realmAccess != null && realmAccess.get("roles") instanceof List<?> list)
                ? list : List.of();
        if (roles.contains("ADMIN")) {
            return Role.ADMIN;
        }
        if (roles.contains("ORGANIZER")) {
            return Role.ORGANIZER;
        }
        return Role.USER;
    }

    private String valueOrDash(String value) {
        return (value == null || value.isBlank()) ? "-" : value;
    }

    private Account findOrThrow(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }
}