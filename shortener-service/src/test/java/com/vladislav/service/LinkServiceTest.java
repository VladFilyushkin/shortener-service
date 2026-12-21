package com.vladislav.service;

import com.vladislav.client.AnalyticsClient;
import com.vladislav.dto.response.ClickStatsResponse;
import com.vladislav.dto.event.LinkClickedEvent;
import com.vladislav.exception.LinkExpiredException;
import com.vladislav.exception.LinkNotFoundException;
import com.vladislav.mapper.LinkMapper;
import com.vladislav.mapper.OutboxMapper;
import com.vladislav.metric.LinkMetrics;
import com.vladislav.repository.LinkRepository;
import com.vladislav.repository.OutboxEventRepository;
import com.vladislav.service.impl.LinkServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static com.vladislav.util.TestData.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LinkServiceTest {

    private static final String BASE_URL = "http://localhost:8080";
    private static final String SHORT_CODE = "abc12345";
    private static final String USER_AGENT = "test-agent";

    @Mock
    private LinkRepository linkRepository;

    @Mock
    private LinkMapper linkMapper;

    @Mock
    private LinkLookupService linkLookupService;

    @Mock
    private OutboxMapper outboxMapper;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private AnalyticsClient analyticsClient;

    @Mock
    private LinkMetrics linkMetrics;

    @InjectMocks
    private LinkServiceImpl linkService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(linkService, "baseUrl", BASE_URL);
    }

    @Test
    void shouldCreateLinkAndBuildShortUrl() {
        var request = getCreateLinkRqForUnit();
        var link = getLinkForUnit();

        when(linkMapper.createEntity(eq(request), anyString())).thenReturn(link);
        when(linkRepository.save(link)).thenReturn(link);

        var result = linkService.createLink(request);

        assertEquals(SHORT_CODE, result.getShortCode());
        assertEquals(BASE_URL + "/" + SHORT_CODE, result.getShortUrl());
        verify(linkRepository).save(link);
    }

    @Test
    void shouldGenerateNewShortCodeWhenPreviousOneIsTaken() {
        var request = getCreateLinkRqForUnit();
        var link = getLinkForUnit();

        when(linkRepository.existsByShortCode(anyString())).thenReturn(true, false);
        when(linkMapper.createEntity(eq(request), anyString())).thenReturn(link);
        when(linkRepository.save(link)).thenReturn(link);

        linkService.createLink(request);

        verify(linkRepository, times(2)).existsByShortCode(anyString());
        verify(linkRepository).save(link);
    }

    @Test
    void shouldRedirectToOriginalUrl() {
        var info = getLinkInfoResponseForUnit();

        when(linkLookupService.find(SHORT_CODE)).thenReturn(info);

        var result = linkService.redirect(SHORT_CODE, USER_AGENT);

        assertEquals(info.getOriginalUrl(), result);
    }

    @Test
    void shouldRedirectWhenExpirationIsInFuture() {
        var info = getLinkInfoResponseWithExpirationForUnit(LocalDateTime.now().plusDays(1));

        when(linkLookupService.find(SHORT_CODE)).thenReturn(info);

        assertEquals(info.getOriginalUrl(), linkService.redirect(SHORT_CODE, USER_AGENT));
    }

    @Test
    void shouldPublishClickEventOnRedirect() {
        var info = getLinkInfoResponseForUnit();
        when(linkLookupService.find(SHORT_CODE)).thenReturn(info);

        try {
            MDC.put("correlationId", "request-1");

            linkService.redirect(SHORT_CODE, USER_AGENT);

            var captor = ArgumentCaptor.forClass(LinkClickedEvent.class);
            verify(outboxMapper).toOutboxEvent(captor.capture(), any());

            var event = captor.getValue();

            assertEquals(SHORT_CODE, event.shortCode());
            assertEquals(info.getOriginalUrl(), event.originalUrl());
            assertEquals(USER_AGENT, event.userAgent());
            assertEquals("request-1", event.correlationId());
            assertNotNull(event.clickedAt());
            assertNotNull(event.eventId());

            assertDoesNotThrow(() -> UUID.fromString(event.eventId()));
        } finally {
            MDC.clear();
        }
    }

    @Test
    void shouldThrowExceptionWhenRedirectLinkIsNotFound() {
        when(linkLookupService.find(SHORT_CODE)).thenThrow(new LinkNotFoundException("not found"));

        assertThrows(LinkNotFoundException.class, () -> linkService.redirect(SHORT_CODE, USER_AGENT));
        verifyNoInteractions(outboxEventRepository);
    }

    @Test
    void shouldThrowExceptionWhenLinkIsExpired() {
        var info = getLinkInfoResponseWithExpirationForUnit(LocalDateTime.now().minusDays(1));

        when(linkLookupService.find(SHORT_CODE)).thenReturn(info);

        assertThrows(LinkExpiredException.class, () -> linkService.redirect(SHORT_CODE, USER_AGENT));
        verifyNoInteractions(outboxEventRepository);
    }

    @Test
    void shouldFindLinkInfo() {
        var info = getLinkInfoResponseForUnit();

        when(linkLookupService.find(SHORT_CODE)).thenReturn(info);

        var result = linkService.getLink(SHORT_CODE);

        assertEquals(info.getShortCode(), result.getShortCode());
        assertEquals(info.getOriginalUrl(), result.getOriginalUrl());
    }

    @Test
    void shouldThrowExceptionWhenLinkInfoIsNotFound() {
        when(linkLookupService.find(SHORT_CODE)).thenThrow(new LinkNotFoundException("not found"));

        assertThrows(LinkNotFoundException.class, () -> linkService.getLink(SHORT_CODE));
    }

    @Test
    void shouldReturnAnalyticsFromClient() {
        var stats = new ClickStatsResponse(SHORT_CODE, 5, Instant.now());
        when(linkLookupService.find(SHORT_CODE)).thenReturn(getLinkInfoResponseForUnit());
        when(analyticsClient.getStats(SHORT_CODE)).thenReturn(stats);

        assertEquals(stats, linkService.getAnalytics(SHORT_CODE));
    }

    @Test
    void shouldNotCallAnalyticsWhenLinkIsNotFound() {
        when(linkLookupService.find(SHORT_CODE)).thenThrow(new LinkNotFoundException("not found"));

        assertThrows(LinkNotFoundException.class, () -> linkService.getAnalytics(SHORT_CODE));
        verifyNoInteractions(analyticsClient);
    }

    @Test
    void shouldDeleteLink() {
        var link = getLinkForUnit();

        when(linkRepository.findByShortCode(SHORT_CODE)).thenReturn(Optional.of(link));

        linkService.deleteLink(SHORT_CODE);

        verify(linkRepository).delete(link);
    }

    @Test
    void shouldThrowExceptionWhenDeletingLinkIsNotFound() {
        when(linkRepository.findByShortCode(SHORT_CODE)).thenReturn(Optional.empty());

        assertThrows(LinkNotFoundException.class, () -> linkService.deleteLink(SHORT_CODE));
        verify(linkRepository, never()).delete(any());
    }

    @Test
    void shouldGenerateDifferentEventIdsForSameCorrelationId() {
        when(linkLookupService.find(SHORT_CODE))
                .thenReturn(getLinkInfoResponseForUnit());

        try {
            MDC.put("correlationId", "request-1");

            linkService.redirect(SHORT_CODE, USER_AGENT);
            linkService.redirect(SHORT_CODE, USER_AGENT);

            var captor = ArgumentCaptor.forClass(LinkClickedEvent.class);
            verify(outboxMapper, times(2)).toOutboxEvent(captor.capture(), any());

            var events = captor.getAllValues();
            var first = events.get(0);
            var second = events.get(1);

            assertEquals("request-1", first.correlationId());
            assertEquals("request-1", second.correlationId());

            assertNotNull(first.eventId());
            assertNotNull(second.eventId());
            assertNotEquals(first.eventId(), second.eventId());
        } finally {
            MDC.clear();
        }
    }
}