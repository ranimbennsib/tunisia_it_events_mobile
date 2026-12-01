package com.tunisiaevents.eventservice.service;

import com.tunisiaevents.eventservice.client.RegistrationClient;
import com.tunisiaevents.eventservice.dto.EventRequest;
import com.tunisiaevents.eventservice.dto.EventResponse;
import com.tunisiaevents.eventservice.entity.Event;
import com.tunisiaevents.eventservice.entity.EventStatus;
import com.tunisiaevents.eventservice.entity.PaymentMode;
import com.tunisiaevents.eventservice.exception.ForbiddenOperationException;
import com.tunisiaevents.eventservice.exception.ResourceNotFoundException;
import com.tunisiaevents.eventservice.mapper.EventMapper;
import com.tunisiaevents.eventservice.messaging.EventPublisher;
import com.tunisiaevents.eventservice.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrganizerEventService {

    private final EventRepository repository;
    private final EventMapper mapper;
    private final RegistrationClient registrationClient;
    private final EventPublisher publisher;

    public EventResponse create(Long organizerId, EventRequest request) {
        validate(request);
        Event event = new Event();
        mapper.apply(event, request);
        event.setOrganizerId(organizerId);
        event.setStatus(EventStatus.PENDING);   // toujours validé par un administrateur
        return mapper.toResponse(repository.save(event));
    }

    public EventResponse update(Long organizerId, Long eventId, EventRequest request) {
        Event event = findOwned(organizerId, eventId);
        if (event.getEndDate().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("Impossible de modifier un événement terminé");
        }
        validate(request);

        // seuls les événements approuvés peuvent avoir des inscrits
        boolean mayHaveRegistrants = event.getStatus() == EventStatus.APPROVED;

        mapper.apply(event, request);
        event.setStatus(EventStatus.PENDING);   // à revalider après modification
        event.setRejectReason(null);
        event.setReviewedBy(null);
        Event saved = repository.save(event);

        if (mayHaveRegistrants) {
            publisher.updated(saved);
        }
        return mapper.toResponse(saved);
    }

    public void delete(Long organizerId, Long eventId) {
        Event event = findOwned(organizerId, eventId);

        // seuls les événements approuvés peuvent avoir des inscrits
        boolean mayHaveRegistrants = event.getStatus() == EventStatus.APPROVED;
        int activeRegistrations = mayHaveRegistrants
                ? registrationClient.countActiveRegistrations(eventId).count()   // appel Feign + circuit breaker
                : 0;

        // payant en ligne avec inscrits : suppression refusée (remboursements à gérer)
        if (event.getPaymentMode() == PaymentMode.ONLINE && activeRegistrations > 0) {
            throw new IllegalStateException(
                    "This paid event has registrations and cannot be deleted");
        }

        boolean upcoming = event.getEndDate().isAfter(LocalDateTime.now());

        repository.delete(event);

        // gratuit ou sur place : on prévient les inscrits via Kafka (seulement si l'événement n'est pas terminé)
        if (activeRegistrations > 0 && upcoming) {
            publisher.cancelled(event);
        }
    }

    public EventResponse getOne(Long organizerId, Long eventId) {
        return mapper.toResponse(findOwned(organizerId, eventId));
    }

    public List<EventResponse> list(Long organizerId, EventStatus status) {
        List<Event> events = (status == null)
                ? repository.findByOrganizerIdOrderByCreatedAtDesc(organizerId)
                : repository.findByOrganizerIdAndStatusOrderByCreatedAtDesc(organizerId, status);
        return events.stream().map(mapper::toResponse).toList();
    }

    // ---------- méthodes privées ----------

    private Event findOwned(Long organizerId, Long eventId) {
        Event event = repository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Événement " + eventId + " introuvable"));
        if (!event.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenOperationException("Cet événement n'appartient pas à cet organisateur");
        }
        return event;
    }

    private void validate(EventRequest r) {
        if (!r.startDate().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("La date de début doit être dans le futur");
        }
        if (!r.endDate().isAfter(r.startDate())) {
            throw new IllegalArgumentException("La date de fin doit être après la date de début");
        }
        if (r.paymentMode() != PaymentMode.FREE && r.price() == null) {
            throw new IllegalArgumentException("Le prix est obligatoire pour un événement payant");
        }
    }
}