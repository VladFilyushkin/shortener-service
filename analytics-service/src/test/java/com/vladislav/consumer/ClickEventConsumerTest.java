package com.vladislav.consumer;

import com.vladislav.dto.ClickEventMessage;
import com.vladislav.service.AnalyticsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ClickEventConsumerTest {

    @Mock
    private AnalyticsService analyticsService;

    private ClickEventConsumer consumer() {
        return new ClickEventConsumer(analyticsService, JsonMapper.builder().build());
    }

    @Test
    void consume_validJson_passesMessageToService() {
        String payload = """
                {"shortCode":"abc12345","originalUrl":"https://example.com",
                 "clickedAt":"2026-11-17T12:00:00Z","userAgent":"test","correlationId":"corr-1"}
                """;

        consumer().consume(payload);

        var captor = ArgumentCaptor.forClass(ClickEventMessage.class);
        verify(analyticsService).recordClick(captor.capture());
        assertEquals("abc12345", captor.getValue().shortCode());
        assertEquals("corr-1", captor.getValue().correlationId());
    }

    @Test
    void consume_invalidJson_throwsAndDoesNotCallService() {
        assertThrows(RuntimeException.class, () -> consumer().consume("not a json"));

        verifyNoInteractions(analyticsService);
    }
}