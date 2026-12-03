package com.tunisiaevents.profileservice.service;

import com.tunisiaevents.profileservice.client.AccountClient;
import com.tunisiaevents.profileservice.client.AccountSummary;
import com.tunisiaevents.profileservice.dto.CreateProfileRequest;
import com.tunisiaevents.profileservice.dto.ProfileResponse;
import com.tunisiaevents.profileservice.dto.UpdateProfileRequest;
import com.tunisiaevents.profileservice.entity.Profile;
import com.tunisiaevents.profileservice.entity.ProfileRole;
import com.tunisiaevents.profileservice.exception.DuplicateResourceException;
import com.tunisiaevents.profileservice.exception.InvalidProfileException;
import com.tunisiaevents.profileservice.exception.ResourceNotFoundException;
import com.tunisiaevents.profileservice.repository.ProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final ProfileRepository repository;
    private final AccountClient accountClient;

    public ProfileService(ProfileRepository repository, AccountClient accountClient) {
        this.repository = repository;
        this.accountClient = accountClient;
    }

    // ---------- appelé par account-service ----------

    @Transactional
    public ProfileResponse create(CreateProfileRequest r) {
        if (repository.existsByAccountId(r.accountId())) {
            throw new DuplicateResourceException("A profile already exists for this account");
        }
        Profile profile = new Profile();
        profile.setAccountId(r.accountId());
        profile.setRole(r.role());
        apply(profile, r.occupation(), r.institution(), r.organizationName(),
                r.description(), r.website(), r.logo());
        return ProfileResponse.from(repository.save(profile));
    }

    @Transactional
    public void delete(Long accountId) {
        Profile profile = repository.findByAccountId(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found"));
        repository.delete(profile);
    }

    // ---------- utilisateur connecté ----------

    @Transactional(readOnly = true)
    public ProfileResponse me(String authorization) {
        AccountSummary account = accountClient.me(authorization);
        return ProfileResponse.from(findByAccountId(account.id()));
    }

    // Met à jour le profil ; le crée s'il n'existe pas (comptes de test, comptes créés via Keycloak)
    @Transactional
    public ProfileResponse updateMe(String authorization, UpdateProfileRequest r) {
        AccountSummary account = accountClient.me(authorization);
        Profile profile = repository.findByAccountId(account.id()).orElseGet(() -> {
            Profile p = new Profile();
            p.setAccountId(account.id());
            p.setRole(toProfileRole(account.role()));
            return p;
        });
        apply(profile, r.occupation(), r.institution(), r.organizationName(),
                r.description(), r.website(), r.logo());
        return ProfileResponse.from(repository.save(profile));
    }

    // ---------- consultation ----------

    @Transactional(readOnly = true)
    public ProfileResponse organizerProfile(Long accountId) {
        Profile profile = findByAccountId(accountId);
        if (profile.getRole() != ProfileRole.ORGANIZER) {
            throw new ResourceNotFoundException("Profile not found");
        }
        return ProfileResponse.from(profile);
    }

    @Transactional(readOnly = true)
    public ProfileResponse getByAccountId(Long accountId) {
        return ProfileResponse.from(findByAccountId(accountId));
    }

    // ---------- méthodes privées ----------

    // Règles par rôle : on ne garde que les champs qui concernent le rôle
    private void apply(Profile p, String occupation, String institution, String organizationName,
                       String description, String website, String logo) {
        switch (p.getRole()) {
            case USER -> {
                if (isBlank(occupation) || isBlank(institution)) {
                    throw new InvalidProfileException("occupation and institution are required for a USER profile");
                }
                p.setOccupation(occupation.trim());
                p.setInstitution(institution.trim());
            }
            case ORGANIZER -> {
                if (isBlank(organizationName)) {
                    throw new InvalidProfileException("organizationName is required for an ORGANIZER profile");
                }
                p.setOrganizationName(organizationName.trim());
                p.setDescription(description);
                p.setWebsite(website);
                p.setLogo(logo);
            }
            case ADMINISTRATOR -> { /* aucun champ de profil */ }
        }
    }

    private ProfileRole toProfileRole(String accountRole) {
        return "ADMIN".equals(accountRole) ? ProfileRole.ADMINISTRATOR : ProfileRole.valueOf(accountRole);
    }

    private Profile findByAccountId(Long accountId) {
        return repository.findByAccountId(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found"));
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}