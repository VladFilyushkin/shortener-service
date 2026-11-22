package com.vladislav.client;

import com.vladislav.dto.response.ClickStatsResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnalyticsClient {

    private final WebClient analyticsWebClient;

    public ClickStatsResponse getStats(String shortCode) {
        try {
            ClickStatsResponse response = analyticsWebClient.get()
                    .uri("/api/analytics/links/{shortCode}", shortCode)
                    .retrieve()
                    .bodyToMono(ClickStatsResponse.class)
                    .timeout(Duration.ofSeconds(3))
                    .block();
            return response != null ? response : ClickStatsResponse.empty(shortCode);
        } catch (Exception e) {
            log.warn("Analytics service unavailable for {}: {}", shortCode, e.getMessage());
            return ClickStatsResponse.empty(shortCode);
        }
    }
}