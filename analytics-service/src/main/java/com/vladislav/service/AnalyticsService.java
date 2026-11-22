package com.vladislav.service;

import com.vladislav.dto.ClickEventMessage;
import com.vladislav.dto.ClickStatsResponse;
import com.vladislav.dto.FailedClickEventResponse;
import com.vladislav.entity.FailedClickEvent;

import java.util.List;

public interface AnalyticsService {

    void recordClick(ClickEventMessage message);
    void saveFailedEvent(String payload, String errorMessage, String originalTopic);
    List<FailedClickEventResponse> getFailedEvents();
    ClickStatsResponse getStats(String shortCode);
}
