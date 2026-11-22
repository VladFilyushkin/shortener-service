package com.vladislav.service;

import com.vladislav.dto.ClickEventMessage;
import com.vladislav.entity.ClickEvent;
import com.vladislav.repository.ClickEventRepository;
import com.vladislav.service.impl.AnalyticsServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    private static final String SHORT_CODE = "abc12345";

    @Mock
    private ClickEventRepository clickEventRepository;

    @InjectMocks
    private AnalyticsServiceImpl analyticsService;

    private ClickEventMessage message(String correlationId) {
        return new ClickEventMessage(SHORT_CODE, "https://example.com", Instant.now(), "test-agent", correlationId);
    }

    @Test
    void recordClick_savesEventToRepository() {
        analyticsService.recordClick(message("corr-1"));

        var captor = ArgumentCaptor.forClass(ClickEvent.class);
        verify(clickEventRepository).save(captor.capture());
        var saved = captor.getValue();
        assertEquals(SHORT_CODE, saved.getShortCode());
        assertEquals("https://example.com", saved.getOriginalUrl());
        assertEquals("test-agent", saved.getUserAgent());
        assertEquals("corr-1", saved.getCorrelationId());
    }

    @Test
    void recordClick_twoEventsForSameShortCode_savesBoth() {
        analyticsService.recordClick(message("corr-1"));
        analyticsService.recordClick(message("corr-2"));

        verify(clickEventRepository, times(2)).save(any(ClickEvent.class));
    }

    @Test
    void recordClick_duplicateCorrelationId_isSkipped() {
        when(clickEventRepository.existsByCorrelationId("corr-1")).thenReturn(true);

        analyticsService.recordClick(message("corr-1"));

        verify(clickEventRepository, never()).save(any());
    }

    @Test
    void getStats_returnsCountAndLastClick() {
        var clickedAt = Instant.parse("2026-11-17T12:00:00Z");
        when(clickEventRepository.countByShortCode(SHORT_CODE)).thenReturn(2L);
        when(clickEventRepository.findFirstByShortCodeOrderByClickedAtDesc(SHORT_CODE))
                .thenReturn(Optional.of(ClickEvent.builder().shortCode(SHORT_CODE).clickedAt(clickedAt).build()));

        var stats = analyticsService.getStats(SHORT_CODE);

        assertEquals(SHORT_CODE, stats.shortCode());
        assertEquals(2, stats.totalClicks());
        assertEquals(clickedAt, stats.lastClickedAt());
    }

    @Test
    void getStats_whenNoClicks_returnsZeros() {
        when(clickEventRepository.countByShortCode(SHORT_CODE)).thenReturn(0L);
        when(clickEventRepository.findFirstByShortCodeOrderByClickedAtDesc(SHORT_CODE)).thenReturn(Optional.empty());

        var stats = analyticsService.getStats(SHORT_CODE);

        assertEquals(0, stats.totalClicks());
        assertNull(stats.lastClickedAt());
    }
}