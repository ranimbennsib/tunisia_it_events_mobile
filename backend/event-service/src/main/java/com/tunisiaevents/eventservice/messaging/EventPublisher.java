package com.tunisiaevents.eventservice.messaging;

import com.tunisiaevents.eventservice.entity.Event;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void approved(Event event) {
        send(EventTopics.EVENT_APPROVED, event);
    }

    public void rejected(Event event) {
        send(EventTopics.EVENT_REJECTED, event);
    }

    public void updated(Event event) {
        send(EventTopics.EVENT_UPDATED, event);
    }

    public void cancelled(Event event) {
        send(EventTopics.EVENT_CANCELLED, event);
    }

    private void send(String topic, Event e) {
        EventMessage message = new EventMessage(
                e.getId(),
                e.getTitle(),
                e.getOrganizerId(),
                e.getCity(),
                e.getStartDate() == null ? null : e.getStartDate().toString(),
                e.getPaymentMode() == null ? null : e.getPaymentMode().name(),
                e.getPrice(),
                e.getCurrency(),
                e.getRejectReason());
        try {
            kafkaTemplate.send(topic, String.valueOf(e.getId()), message);
            log.info("Message publié sur {} pour l'événement {}", topic, e.getId());
        } catch (Exception ex) {
            log.warn("Message {} non publié pour l'événement {} : {}", topic, e.getId(), ex.getMessage());
        }
    }
}