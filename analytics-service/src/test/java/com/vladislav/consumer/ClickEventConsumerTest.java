package com.vladislav.consumer;

import com.vladislav.dto.ClickEventMessage;
import com.vladislav.service.AnalyticsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClickEventConsumerTest {

    private static final String PAYLOAD = """
            {
              "shortCode": "abc12345",
              "originalUrl": "https://example.com",
              "clickedAt": "2026-11-22T12:00:00Z",
              "userAgent": "test-agent",
              "correlationId": "request-1",
              "eventId": "event-1"
            }
            """;

    @Mock
    private AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    private ClickEventConsumer consumer() {
        return new ClickEventConsumer(
                analyticsService,
                JsonMapper.builder().build()
        );
    }

    @Test
    void consume_validJson_restoresMdcAndPassesEventToService() {
        doAnswer(invocation -> {
            assertEquals("request-1", MDC.get("correlationId"));
            return null;
        }).when(analyticsService).recordClick(any(ClickEventMessage.class));

        consumer().consume(PAYLOAD);

        var captor = ArgumentCaptor.forClass(ClickEventMessage.class);
        verify(analyticsService).recordClick(captor.capture());

        var message = captor.getValue();

        assertEquals("abc12345", message.shortCode());
        assertEquals("request-1", message.correlationId());
        assertEquals("event-1", message.eventId());

        assertNull(MDC.get("correlationId"));
    }

    @Test
    void consume_serviceFailure_propagatesExceptionAndClearsMdc() {
        var failure = new IllegalStateException("Database unavailable");

        doAnswer(invocation -> {
            assertEquals("request-1", MDC.get("correlationId"));
            throw failure;
        }).when(analyticsService).recordClick(any(ClickEventMessage.class));

        var thrown = assertThrows(
                IllegalStateException.class,
                () -> consumer().consume(PAYLOAD)
        );

        assertSame(failure, thrown);
        assertNull(MDC.get("correlationId"));
    }

    @Test
    void consume_invalidJson_doesNotCallServiceAndClearsMdc() {
        assertThrows(
                RuntimeException.class,
                () -> consumer().consume("not a json")
        );

        verifyNoInteractions(analyticsService);
        assertNull(MDC.get("correlationId"));
    }
}