package com.vladislav.dto;

import com.vladislav.entity.FailedClickEvent;

import java.time.Instant;

public record FailedClickEventResponse(Long id,
                                       String payload,
                                       String errorMessage,
                                       String originalTopic,
                                       Instant failedAt) {

    public static FailedClickEventResponse from(FailedClickEvent event) {
        return new FailedClickEventResponse(
                event.getId(),
                event.getPayload(),
                event.getErrorMessage(),
                event.getOriginalTopic(),
                event.getFailedAt());
    }
}