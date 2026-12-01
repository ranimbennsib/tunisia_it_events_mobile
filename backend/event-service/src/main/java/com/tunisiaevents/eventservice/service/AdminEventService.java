package com.tunisiaevents.eventservice.service;

import com.tunisiaevents.eventservice.dto.EventResponse;
import com.tunisiaevents.eventservice.dto.RejectRequest;
import com.tunisiaevents.eventservice.entity.Event;
import com.tunisiaevents.eventservice.entity.EventStatus;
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
public class AdminEventService {

    private final EventRepository repository;
    private final EventMapper mapper;
    private final EventPublisher publisher;

    public List<EventResponse> listByStatus(EventStatus status) {
        return repository.findByStatusOrderByCreatedAtAsc(status).stream()
                .map(mapper::toResponse).toList();
    }

    public EventResponse approve(Long eventId, Long adminId) {
        Event event = findPending(eventId);
        event.setStatus(EventStatus.APPROVED);
        event.setReviewedBy(adminId);
        event.setRejectReason(null);

        // date de première annonce, conservée si l'événement est ré-approuvé
        if (event.getAnnouncedAt() == null) {
            event.setAnnouncedAt(LocalDateTime.now());
        }
        Event saved = repository.save(event);

        publisher.approved(saved);
        return mapper.toResponse(saved);
    }

    public EventResponse reject(Long eventId, Long adminId, RejectRequest request) {
        Event event = findPending(eventId);
        event.setStatus(EventStatus.REJECTED);
        event.setReviewedBy(adminId);
        event.setRejectReason(request.reason());
        Event saved = repository.save(event);

        publisher.rejected(saved);
        return mapper.toResponse(saved);
    }

    private Event findPending(Long eventId) {
        Event event = repository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Événement " + eventId + " introuvable"));
        if (event.getStatus() != EventStatus.PENDING) {
            throw new IllegalStateException("Seuls les événements en attente peuvent être traités");
        }
        return event;
    }
}