package com.vladislav.service;

import com.vladislav.dto.request.CreateLinkRequest;
import com.vladislav.dto.response.ClickStatsResponse;
import com.vladislav.dto.response.LinkInfoResponse;
import com.vladislav.dto.response.LinkResponse;

public interface LinkService {

    LinkResponse createLink(CreateLinkRequest request);

    String redirect(String shortCode, String userAgent);

    LinkInfoResponse getLink(String shortCode);

    void deleteLink(String shortCode);

    ClickStatsResponse getAnalytics(String shortCode);

}