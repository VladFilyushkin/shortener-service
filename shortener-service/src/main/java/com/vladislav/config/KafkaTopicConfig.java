package com.vladislav.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    public static final String LINK_CLICK_TOPIC = "link-clicks";


    @Bean
    public NewTopic linkClicksTopic() {
        return TopicBuilder.name(LINK_CLICK_TOPIC)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
