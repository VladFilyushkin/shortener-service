package com.vladislav.mapper;

import com.vladislav.dto.event.LinkClickedEvent;
import com.vladislav.entity.OutboxEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface OutboxMapper {

    @Mapping(target = "id", expression = "java(java.util.UUID.fromString(event.eventId()))")
    @Mapping(target = "aggregateType", constant = "Link")
    @Mapping(target = "aggregateId", source = "event.shortCode")
    @Mapping(target = "eventType", constant = "LinkClicked")
    @Mapping(target = "payload", source = "payload")
    @Mapping(target = "status", constant = "PENDING")
    @Mapping(target = "createdAt", expression = "java(java.time.Instant.now())")
    OutboxEvent toOutboxEvent(LinkClickedEvent event, String payload);
}