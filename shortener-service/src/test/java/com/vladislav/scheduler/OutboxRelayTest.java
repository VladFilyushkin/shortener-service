package com.vladislav.scheduler;

import com.vladislav.entity.OutboxEvent;
import com.vladislav.entity.OutboxStatus;
import com.vladislav.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @InjectMocks
    private OutboxRelay outboxRelay;

    private OutboxEvent pendingEvent(String aggregateId) {
        OutboxEvent event = new OutboxEvent();
        event.setId(UUID.randomUUID());
        event.setAggregateId(aggregateId);
        event.setPayload("{}");
        event.setStatus(OutboxStatus.PENDING);
        return event;
    }

    @Test
    void processOutbox_whenKafkaAvailable_marksSent() {
        OutboxEvent event = pendingEvent("abc12345");
        when(outboxEventRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));

        outboxRelay.processOutbox();

        assertEquals(OutboxStatus.SENT, event.getStatus());
        assertNotNull(event.getSentAt());
        verify(outboxEventRepository).save(event);
    }

    @Test
    void processOutbox_whenKafkaFails_keepsPending() {
        OutboxEvent event = pendingEvent("abc12345");
        when(outboxEventRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("kafka down")));

        outboxRelay.processOutbox();

        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertNull(event.getSentAt());
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void processOutbox_whenFirstEventFails_doesNotSendNext() {
        OutboxEvent first = pendingEvent("first");
        OutboxEvent second = pendingEvent("second");
        when(outboxEventRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(first, second));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("kafka down")));

        outboxRelay.processOutbox();

        verify(kafkaTemplate, times(1)).send(anyString(), anyString(), anyString());
        assertEquals(OutboxStatus.PENDING, second.getStatus());
    }
}