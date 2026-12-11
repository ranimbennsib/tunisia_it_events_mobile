package com.tunisiaevents.eventservice.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tunisiaevents.eventservice.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class RegistrationEventsListener {

    private final EventRepository eventRepository;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = {EventTopics.REGISTRATION_CONFIRMED, EventTopics.REGISTRATION_CANCELLED},
            groupId = "event-service")
    @Transactional
    public void onRegistrationMessage(ConsumerRecord<String, String> record) {
        try {
            JsonNode msg = objectMapper.readTree(record.value());
            long eventId = msg.path("eventId").asLong();
            int delta = EventTopics.REGISTRATION_CONFIRMED.equals(record.topic()) ? 1 : -1;

            eventRepository.findById(eventId).ifPresentOrElse(event -> {
                int current = event.getRegisteredCount() == null ? 0 : event.getRegisteredCount();
                event.setRegisteredCount(Math.max(0, current + delta));
                eventRepository.save(event);
                log.info("Kafka {} reçu : événement {} -> {} inscrit(s)",
                        record.topic(), eventId, event.getRegisteredCount());
            }, () -> log.warn("Kafka {} : événement {} introuvable", record.topic(), eventId));

        } catch (Exception e) {
            log.error("Message Kafka {} ignoré : {}", record.topic(), e.getMessage());
        }
    }
}