package com.vladislav.service;

import com.vladislav.dto.ClickEventMessage;
import com.vladislav.entity.ClickEvent;
import com.vladislav.repository.ClickEventRepository;
import com.vladislav.repository.FailedClickEventRepository;
import com.vladislav.service.impl.AnalyticsServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    private static final String SHORT_CODE = "abc12345";
    private static final String CORRELATION_ID = "request-1";
    private static final Instant CLICKED_AT =
            Instant.parse("2026-11-22T12:00:00Z");

    @Mock
    private ClickEventRepository clickEventRepository;

    @Mock
    private FailedClickEventRepository failedClickEventRepository;

    @InjectMocks
    private AnalyticsServiceImpl analyticsService;

    private ClickEventMessage message(String eventId) {
        return new ClickEventMessage(
                SHORT_CODE,
                "https://example.com",
                CLICKED_AT,
                "test-agent",
                CORRELATION_ID,
                eventId
        );
    }

    @Test
    void recordClick_savesAllEventFields() {
        analyticsService.recordClick(message("event-1"));

        var captor = ArgumentCaptor.forClass(ClickEvent.class);
        verify(clickEventRepository).save(captor.capture());

        ClickEvent saved = captor.getValue();

        assertAll(
                () -> assertEquals(SHORT_CODE, saved.getShortCode()),
                () -> assertEquals(
                        "https://example.com", saved.getOriginalUrl()),
                () -> assertEquals(CLICKED_AT, saved.getClickedAt()),
                () -> assertEquals("test-agent", saved.getUserAgent()),
                () -> assertEquals(
                        CORRELATION_ID, saved.getCorrelationId()),
                () -> assertEquals("event-1", saved.getEventId())
        );
    }

    @Test
    void recordClick_sameCorrelationIdButDifferentEventIds_savesBoth() {
        analyticsService.recordClick(message("event-1"));
        analyticsService.recordClick(message("event-2"));

        var captor = ArgumentCaptor.forClass(ClickEvent.class);
        verify(clickEventRepository, times(2)).save(captor.capture());

        var savedEvents = captor.getAllValues();

        assertEquals("event-1", savedEvents.get(0).getEventId());
        assertEquals("event-2", savedEvents.get(1).getEventId());

        assertEquals(
                CORRELATION_ID, savedEvents.get(0).getCorrelationId());
        assertEquals(
                CORRELATION_ID, savedEvents.get(1).getCorrelationId());
    }

    @Test
    void recordClick_alreadySavedEventId_skipsSaving() {
        when(clickEventRepository.existsByEventId("event-1"))
                .thenReturn(true);

        analyticsService.recordClick(message("event-1"));

        verify(clickEventRepository, never()).save(any());
    }

    @Test
    void recordClick_repositoryFailure_propagatesException() {
        var failure = new IllegalStateException("Database unavailable");

        when(clickEventRepository.save(any(ClickEvent.class)))
                .thenThrow(failure);

        var thrown = assertThrows(
                IllegalStateException.class,
                () -> analyticsService.recordClick(message("event-1"))
        );

        assertSame(failure, thrown);
    }

    @Test
    void getStats_returnsCountAndLastClick() {
        when(clickEventRepository.countByShortCode(SHORT_CODE))
                .thenReturn(2L);

        when(clickEventRepository
                .findFirstByShortCodeOrderByClickedAtDesc(SHORT_CODE))
                .thenReturn(Optional.of(
                        ClickEvent.builder()
                                .shortCode(SHORT_CODE)
                                .clickedAt(CLICKED_AT)
                                .build()
                ));

        var stats = analyticsService.getStats(SHORT_CODE);

        assertEquals(SHORT_CODE, stats.shortCode());
        assertEquals(2L, stats.totalClicks());
        assertEquals(CLICKED_AT, stats.lastClickedAt());
    }

    @Test
    void getStats_noClicks_returnsZeros() {
        when(clickEventRepository.countByShortCode(SHORT_CODE))
                .thenReturn(0L);

        when(clickEventRepository
                .findFirstByShortCodeOrderByClickedAtDesc(SHORT_CODE))
                .thenReturn(Optional.empty());

        var stats = analyticsService.getStats(SHORT_CODE);

        assertEquals(SHORT_CODE, stats.shortCode());
        assertEquals(0L, stats.totalClicks());
        assertNull(stats.lastClickedAt());
    }
}