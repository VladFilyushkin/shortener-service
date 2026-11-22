package com.vladislav.producer;

import com.vladislav.config.KafkaTopicConfig;
import com.vladislav.dto.event.LinkClickedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class LinkClickProducer {


    private final KafkaTemplate<String, LinkClickedEvent> kafkaTemplate;

    public void send(LinkClickedEvent event) {
        try {
            kafkaTemplate.send(KafkaTopicConfig.LINK_CLICK_TOPIC, event.shortCode(), event)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.warn(
                                    "Failed to publish click event: shortCode={}, correlationId={}",
                                    event.shortCode(),
                                    event.correlationId(),
                                    ex
                            );
                        }
                    });
        } catch (KafkaException e) {
            log.warn(
                    "Failed to send click event: shortCode={}, correlationId={}",
                    event.shortCode(),
                    event.correlationId(),
                    e
            );
        }
    }
}