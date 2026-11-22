package com.vladislav.dto.response;

import java.time.Instant;

public record ClickStatsResponse(String shortCode, long totalClicks, Instant lastClickedAt) {

    public static ClickStatsResponse empty(String shortCode) {
        return new ClickStatsResponse(shortCode, 0, null);
    }
}