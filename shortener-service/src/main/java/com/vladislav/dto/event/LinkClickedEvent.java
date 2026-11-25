package com.vladislav.dto.event;

import java.time.Instant;

public record LinkClickedEvent(String shortCode,
                               String originalUrl,
                               Instant clickedAt,
                               String userAgent,
                               String correlationId,
                               String eventId) {
}
