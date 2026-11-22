package com.vladislav.controller;

import com.vladislav.dto.ClickStatsResponse;
import com.vladislav.dto.FailedClickEventResponse;
import com.vladislav.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/failed")
    public List<FailedClickEventResponse> getFailed() {
        return analyticsService.getFailedEvents();
    }

    @GetMapping("/links/{shortCode}")
    public ClickStatsResponse getStats(@PathVariable String shortCode) {
        return analyticsService.getStats(shortCode);
    }
}