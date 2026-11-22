package com.vladislav.client;

import com.vladislav.dto.response.ClickStatsResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AnalyticsClientTest {

    private static final String SHORT_CODE = "abc12345";

    private AnalyticsClient clientWith(ExchangeFunction exchange) {
        WebClient webClient = WebClient.builder()
                .baseUrl("http://analytics.test")
                .exchangeFunction(exchange)
                .build();
        return new AnalyticsClient(webClient);
    }

    private void assertDefaultResponse(ClickStatsResponse result) {
        assertEquals(SHORT_CODE, result.shortCode());
        assertEquals(0, result.totalClicks());
        assertNull(result.lastClickedAt());
    }

    @Test
    void getStats_whenServiceUnavailable_returnsDefaultResponse() {
        var client = clientWith(request -> Mono.error(new IllegalStateException("connection refused")));

        assertDefaultResponse(client.getStats(SHORT_CODE));
    }

    @Test
    void getStats_whenServiceReturnsServerError_returnsDefaultResponse() {
        var client = clientWith(request -> Mono.just(ClientResponse.create(HttpStatus.INTERNAL_SERVER_ERROR).build()));

        assertDefaultResponse(client.getStats(SHORT_CODE));
    }

    @Test
    void getStats_whenServiceIsTooSlow_returnsDefaultResponseAfterTimeout() {
        var client = clientWith(request -> Mono.never());

        assertDefaultResponse(client.getStats(SHORT_CODE));
    }

    @Test
    void getStats_whenServiceResponds_returnsParsedStats() {
        var client = clientWith(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body("{\"shortCode\":\"abc12345\",\"totalClicks\":7,\"lastClickedAt\":null}")
                .build()));

        var result = client.getStats(SHORT_CODE);

        assertEquals(SHORT_CODE, result.shortCode());
        assertEquals(7, result.totalClicks());
    }
}