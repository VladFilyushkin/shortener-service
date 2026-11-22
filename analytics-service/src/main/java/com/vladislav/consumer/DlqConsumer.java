package com.vladislav.consumer;

import com.vladislav.service.AnalyticsService;
import lombok   .RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class DlqConsumer {

    private final AnalyticsService analyticsService;

    @KafkaListener(topics = "link-clicks-dead-letter", groupId = "analytics-service-dlq")
    public void consume(String payload,
                        @Header(name = KafkaHeaders.DLT_EXCEPTION_MESSAGE, required = false) byte[] errorMessage,
                        @Header(name = KafkaHeaders.DLT_ORIGINAL_TOPIC, required = false) byte[] originalTopic) {
        analyticsService.saveFailedEvent(payload, asString(errorMessage), asString(originalTopic));
    }

    private String asString(byte[] bytes) {
        return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
    }
}