package com.vladislav.service.impl;

import com.vladislav.dto.ClickEventMessage;
import com.vladislav.dto.ClickStatsResponse;
import com.vladislav.dto.FailedClickEventResponse;
import com.vladislav.entity.ClickEvent;
import com.vladislav.entity.FailedClickEvent;
import com.vladislav.repository.ClickEventRepository;
import com.vladislav.repository.FailedClickEventRepository;
import com.vladislav.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsServiceImpl implements AnalyticsService {

    private final ClickEventRepository clickEventRepository;
    private final FailedClickEventRepository failedClickEventRepository;

    @Override
    public void recordClick(ClickEventMessage message) {
        String eventId = message.eventId();
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("Event must contain eventId");
        }

        if (clickEventRepository.existsByEventId(message.eventId())) {
            log.info("Duplicate click event skipped: {}", message.eventId());
            return;
        }

        clickEventRepository.save(ClickEvent.builder()
                .shortCode(message.shortCode())
                .originalUrl(message.originalUrl())
                .clickedAt(message.clickedAt())
                .userAgent(message.userAgent())
                .correlationId(message.correlationId())
                .eventId(eventId)
                .build());

        log.info("Click received: shortCode={}, eventId={}",
                message.shortCode(), message.eventId());
    }

    @Override
    @Transactional
    public void saveFailedEvent(String payload, String errorMessage, String originalTopic) {
        failedClickEventRepository.save(FailedClickEvent.builder()
                .payload(payload)
                .errorMessage(errorMessage)
                .originalTopic(originalTopic)
                .failedAt(Instant.now())
                .build());
        log.warn("Failed click event stored: {}", errorMessage);
    }

    @Transactional(readOnly = true)
    public List<FailedClickEventResponse> getFailedEvents() {
        return failedClickEventRepository.findAll().stream()
                .map(FailedClickEventResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ClickStatsResponse getStats(String shortCode) {
        long total = clickEventRepository.countByShortCode(shortCode);
        Instant last = clickEventRepository.findFirstByShortCodeOrderByClickedAtDesc(shortCode)
                .map(ClickEvent::getClickedAt)
                .orElse(null);
        return new ClickStatsResponse(shortCode, total, last);
    }
}
