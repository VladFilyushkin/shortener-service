package com.vladislav.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LinkInfoResponse implements Serializable {

    private String originalUrl;

    private String shortCode;

    private Instant expiresAt;

    private Instant createdAt;

}
