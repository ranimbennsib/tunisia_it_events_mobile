package com.tunisiaevents.eventservice.repository;

import com.tunisiaevents.eventservice.entity.Event;
import com.tunisiaevents.eventservice.entity.EventStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long> {

    // Organisateur
    List<Event> findByOrganizerIdOrderByCreatedAtDesc(Long organizerId);

    List<Event> findByOrganizerIdAndStatusOrderByCreatedAtDesc(Long organizerId, EventStatus status);

    // Utilisateur
    List<Event> findByStatusOrderByStartDateAsc(EventStatus status);

    // Administrateur
    List<Event> findByStatusOrderByCreatedAtAsc(EventStatus status);
}