package com.tunisiaevents.eventservice.service;

import com.tunisiaevents.eventservice.dto.EventResponse;
import com.tunisiaevents.eventservice.entity.Event;
import com.tunisiaevents.eventservice.entity.EventStatus;
import com.tunisiaevents.eventservice.entity.EventType;
import com.tunisiaevents.eventservice.entity.PaymentMode;
import com.tunisiaevents.eventservice.exception.ResourceNotFoundException;
import com.tunisiaevents.eventservice.mapper.EventMapper;
import com.tunisiaevents.eventservice.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserEventService {

    private final EventRepository repository;
    private final EventMapper mapper;

    // Un utilisateur ne voit que les événements APPROUVÉS
    public List<EventResponse> search(String city, EventType type, String domain,
                                      PaymentMode paymentMode, String keyword,
                                      boolean upcomingOnly) {
        LocalDateTime now = LocalDateTime.now();
        return repository.findByStatusOrderByStartDateAsc(EventStatus.APPROVED).stream()
                .filter(e -> !upcomingOnly || e.getEndDate().isAfter(now))
                .filter(e -> city == null || city.equalsIgnoreCase(e.getCity()))
                .filter(e -> type == null || type == e.getEventType())
                .filter(e -> domain == null || domain.equalsIgnoreCase(e.getDomain()))
                .filter(e -> paymentMode == null || paymentMode == e.getPaymentMode())
                .filter(e -> keyword == null || e.getTitle().toLowerCase().contains(keyword.toLowerCase()))
                .map(mapper::toResponse)
                .toList();
    }

    public EventResponse getById(Long eventId) {
        Event event = repository.findById(eventId)
                .filter(e -> e.getStatus() == EventStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException("Événement " + eventId + " introuvable"));
        return mapper.toResponse(event);
    }
}