package com.vladislav.service.impl;

import com.vladislav.client.AnalyticsClient;
import com.vladislav.dto.request.CreateLinkRequest;
import com.vladislav.dto.response.ClickStatsResponse;
import com.vladislav.dto.response.LinkInfoResponse;
import com.vladislav.dto.response.LinkResponse;
import com.vladislav.entity.Link;
import com.vladislav.dto.event.LinkClickedEvent;
import com.vladislav.exception.LinkExpiredException;
import com.vladislav.exception.LinkNotFoundException;
import com.vladislav.mapper.LinkMapper;
import com.vladislav.mapper.OutboxMapper;
import com.vladislav.metric.LinkMetrics;
import com.vladislav.repository.LinkRepository;
import com.vladislav.repository.OutboxEventRepository;
import com.vladislav.service.LinkLookupService;
import com.vladislav.service.LinkService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class LinkServiceImpl implements LinkService {

    private final LinkRepository linkRepository;
    private final LinkMapper linkMapper;
    private final LinkLookupService linkLookupService;
    private final AnalyticsClient analyticsClient;
    private final LinkMetrics linkMetrics;
    private final OutboxEventRepository outBoxEventRepository;
    private final OutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;
    @Value("${app.url}")
    private String baseUrl;

    @Override
    public LinkResponse createLink(CreateLinkRequest request) {
        String shortCode;
        do {
            shortCode = generateShortCode();
        } while (linkRepository.existsByShortCode(shortCode));

        Link link = linkMapper.createEntity(request, shortCode);

        Link savedLink = linkRepository.save(link);

        linkMetrics.incrementCreated();

        return LinkResponse.builder()
                .shortCode(savedLink.getShortCode())
                .shortUrl(baseUrl + "/" + savedLink.getShortCode())
                .build();
    }

    @Override
    @Transactional
    public String redirect(String shortCode, String userAgent) {
        LinkInfoResponse link = linkLookupService.find(shortCode);
        if (link.getExpiresAt() != null && link.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new LinkExpiredException("Link is already expired");
        }

        log.info("Redirect for shortcode={}", shortCode);

        LinkClickedEvent event = new LinkClickedEvent(
                shortCode,
                link.getOriginalUrl(),
                Instant.now(),
                userAgent,
                MDC.get("correlationId"),
                UUID.randomUUID().toString()
        );

        String payload = objectMapper.writeValueAsString(event);
        outBoxEventRepository.save(outboxMapper.toOutboxEvent(event, payload));

        linkMetrics.incrementClicks();

        return link.getOriginalUrl();
    }

    @Override
    public LinkInfoResponse getLink(String shortCode) {
        return linkLookupService.find(shortCode);
    }

    @Override
    @CacheEvict(cacheNames = "link", key = "#shortCode")
    public void deleteLink(String shortCode) {
        linkRepository.delete(findOrThrow(shortCode));
    }

    @Override
    public ClickStatsResponse getAnalytics(String shortCode) {
        linkLookupService.find(shortCode);
        return analyticsClient.getStats(shortCode);
    }

    private String generateShortCode() {
        String uuid = UUID.randomUUID().toString();
        return uuid.replace("-", "").substring(0, 8);
    }

    private Link findOrThrow(String shortCode) {
        return linkRepository.findByShortCode(shortCode)
                .orElseThrow(() ->
                        new LinkNotFoundException("Link with shortcode " + shortCode + " is not found"));
    }
}
