package com.tunisiaevents.eventservice.messaging;

public record EventMessage(
        Long eventId,
        String title,
        Long organizerId,
        String city,
        String startDate,
        String paymentMode,
        Double price,
        String currency,
        String rejectReason
) {}