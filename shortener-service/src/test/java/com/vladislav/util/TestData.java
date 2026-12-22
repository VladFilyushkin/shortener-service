package com.vladislav.util;

import com.vladislav.dto.request.CreateLinkRequest;
import com.vladislav.dto.response.LinkInfoResponse;
import com.vladislav.entity.Link;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

public class TestData {

    public static final JsonMapper OBJECT_MAPPER = JsonMapper.builder().build();

    private static final String CREATE_LINK_RQ_BODY = "bodyRq/create-link.json";
    private static final String CREATE_INVALID_LINK_RQ_BODY = "bodyRq/create-invalid-link.json";
    private static final String CREATE_EXPIRED_LINK_RQ_BODY = "bodyRq/create-expired-link.json";

    public static <T> T deserialize(String path, Class<T> clazz) {
        return OBJECT_MAPPER.readValue(TestData.class.getClassLoader().getResourceAsStream(path), clazz);
    }

    public static CreateLinkRequest getCreateLinkRqBody() {
        return deserialize(CREATE_LINK_RQ_BODY, CreateLinkRequest.class);
    }

    public static CreateLinkRequest getInvalidLinkRqBody() {
        return deserialize(CREATE_INVALID_LINK_RQ_BODY, CreateLinkRequest.class);
    }

    public static CreateLinkRequest getExpiredLinkRqBody() {
        return deserialize(CREATE_EXPIRED_LINK_RQ_BODY, CreateLinkRequest.class);
    }

    public static CreateLinkRequest getCreateLinkRqForUnit() {
        return new CreateLinkRequest("https://example.com/page", null);
    }

    public static Link getLinkForUnit() {
        return Link.builder()
                .shortCode("abc12345")
                .originalUrl("https://example.com/page")
                .build();
    }

    public static LinkInfoResponse getLinkInfoResponseForUnit() {
        return LinkInfoResponse.builder()
                .shortCode("abc12345")
                .originalUrl("https://example.com/page")
                .build();
    }

    public static LinkInfoResponse getLinkInfoResponseWithExpirationForUnit(Instant expiresAt) {
        return LinkInfoResponse.builder()
                .shortCode("abc12345")
                .originalUrl("https://example.com/page")
                .expiresAt(expiresAt)
                .build();
    }
}