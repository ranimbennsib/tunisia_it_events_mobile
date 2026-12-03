package com.tunisiaevents.profileservice.dto;

import com.tunisiaevents.profileservice.entity.Profile;
import com.tunisiaevents.profileservice.entity.ProfileRole;

import java.time.Instant;

public record ProfileResponse(
        Long id,
        Long accountId,
        ProfileRole role,
        String occupation,
        String institution,
        String organizationName,
        String description,
        String website,
        String logo,
        Instant updatedAt
) {
    public static ProfileResponse from(Profile p) {
        return new ProfileResponse(p.getId(), p.getAccountId(), p.getRole(),
                p.getOccupation(), p.getInstitution(), p.getOrganizationName(),
                p.getDescription(), p.getWebsite(), p.getLogo(), p.getUpdatedAt());
    }
}