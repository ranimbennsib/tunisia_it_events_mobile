package com.tunisiaevents.profileservice.dto;

import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(max = 255) String occupation,
        @Size(max = 255) String institution,
        @Size(max = 255) String organizationName,
        @Size(max = 2000) String description,
        @Size(max = 255) String website,
        @Size(max = 255) String logo
) {}