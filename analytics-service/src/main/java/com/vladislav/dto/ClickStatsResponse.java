package com.vladislav.dto;

import java.time.Instant;

public record ClickStatsResponse(String shortCode, long totalClicks, Instant lastClickedAt) {
}
