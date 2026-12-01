package com.tunisiaevents.accountservice.dto;

import com.tunisiaevents.accountservice.entity.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(
        @NotNull
        AccountStatus status
) {}