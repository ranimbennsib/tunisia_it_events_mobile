package com.tunisiaevents.eventservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "registration-service", fallback = RegistrationClientFallback.class)
public interface RegistrationClient {

    // Nombre d'inscriptions actives (non annulées) d'un événement
    @GetMapping("/api/registrations/event/{id}/count")
    CountResponse countActiveRegistrations(@PathVariable("id") Long eventId);
}