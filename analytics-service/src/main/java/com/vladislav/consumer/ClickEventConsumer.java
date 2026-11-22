package com.vladislav.consumer;

import com.vladislav.dto.ClickEventMessage;
import com.vladislav.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class ClickEventConsumer {

    private final AnalyticsService analyticsService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "link-clicks")
    public void consume(String payload) {
        ClickEventMessage message = objectMapper.readValue(payload, ClickEventMessage.class);
        analyticsService.recordClick(message);

    }
}
