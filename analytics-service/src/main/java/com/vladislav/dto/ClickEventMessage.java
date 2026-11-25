package com.vladislav.dto;

import java.time.Instant;

public record ClickEventMessage(String shortCode,
                                String originalUrl,
                                Instant clickedAt,
                                String userAgent,
                                String correlationId,
                                String eventId) {
}
