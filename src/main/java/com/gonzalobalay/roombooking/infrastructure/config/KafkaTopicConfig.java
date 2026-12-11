package com.gonzalobalay.roombooking.infrastructure.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    NewTopic bookingEventsTopic() {
        return TopicBuilder.name("booking-events").partitions(6).replicas(1).build();   // 1 broker in dev
    }
}