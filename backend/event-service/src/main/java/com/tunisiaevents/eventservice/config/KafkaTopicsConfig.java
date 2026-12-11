package com.tunisiaevents.eventservice.config;

import com.tunisiaevents.eventservice.messaging.EventTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic eventApprovedTopic() {
        return TopicBuilder.name(EventTopics.EVENT_APPROVED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic eventRejectedTopic() {
        return TopicBuilder.name(EventTopics.EVENT_REJECTED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic eventUpdatedTopic() {
        return TopicBuilder.name(EventTopics.EVENT_UPDATED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic eventCancelledTopic() {
        return TopicBuilder.name(EventTopics.EVENT_CANCELLED).partitions(1).replicas(1).build();
    }
        @Bean
    public NewTopic registrationConfirmedTopic() {
        return TopicBuilder.name(EventTopics.REGISTRATION_CONFIRMED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic registrationCancelledTopic() {
        return TopicBuilder.name(EventTopics.REGISTRATION_CANCELLED).partitions(1).replicas(1).build();
    }
}