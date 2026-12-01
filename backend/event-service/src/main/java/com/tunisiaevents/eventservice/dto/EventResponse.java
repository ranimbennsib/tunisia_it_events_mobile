package com.tunisiaevents.eventservice.dto;

import com.tunisiaevents.eventservice.entity.EventStatus;
import com.tunisiaevents.eventservice.entity.EventType;
import com.tunisiaevents.eventservice.entity.PaymentMode;

import java.time.LocalDateTime;

public record EventResponse(
        Long id,
        String title,
        String description,
        String domain,
        LocalDateTime startDate,
        LocalDateTime endDate,
        String city,
        String address,
        int capacity,
        PaymentMode paymentMode,
        Double price,
        String currency,
        String image,
        EventType eventType,
        EventStatus status,
        String rejectReason,
        LocalDateTime createdAt,
        Long organizerId
) {}