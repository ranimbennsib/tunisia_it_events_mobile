package com.tunisiaevents.eventservice.dto;

import jakarta.validation.constraints.NotBlank;

public record RejectRequest(
        @NotBlank String reason
) {}