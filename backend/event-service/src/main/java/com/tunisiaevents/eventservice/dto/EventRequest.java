package com.tunisiaevents.eventservice.dto;

import com.tunisiaevents.eventservice.entity.EventType;
import com.tunisiaevents.eventservice.entity.PaymentMode;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

public record EventRequest(
        @NotBlank String title,
        @NotBlank String description,
        String domain,
        @NotNull LocalDateTime startDate,
        @NotNull LocalDateTime endDate,
        @NotBlank String city,
        String address,
        @Min(1) int capacity,
        @NotNull PaymentMode paymentMode,
        @PositiveOrZero Double price,
        String currency,
        String image,
        @NotNull EventType eventType
) {}