package com.tunisiaevents.eventservice.client;

import org.springframework.stereotype.Component;

@Component
public class RegistrationClientFallback implements RegistrationClient {

    @Override
    public CountResponse countActiveRegistrations(Long eventId) {
        throw new IllegalStateException(
                "Impossible de vérifier les inscriptions pour le moment, réessayez plus tard");
    }
}