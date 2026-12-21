package com.vladislav.service;

import com.vladislav.controller.AbstractIntegrationControllerTest;
import com.vladislav.entity.OutboxStatus;
import com.vladislav.mapper.LinkMapper;
import com.vladislav.metric.LinkMetrics;
import com.vladislav.repository.LinkRepository;
import com.vladislav.repository.OutboxEventRepository;
import lombok.SneakyThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static com.vladislav.util.TestData.getCreateLinkRqBody;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;

class OutboxRollbackTest extends AbstractIntegrationControllerTest {

    private static final String SHORT_CODE = "abc12345";

    @Autowired
    private LinkService linkService;

    @Autowired
    private LinkRepository linkRepository;

    @Autowired
    private LinkMapper linkMapper;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @MockitoSpyBean
    private LinkMetrics linkMetrics;

    @SneakyThrows
    @BeforeEach
    void beforeEach() {
        outboxEventRepository.deleteAll();
        linkRepository.deleteAll();
        linkRepository.save(linkMapper.createEntity(getCreateLinkRqBody(), SHORT_CODE));
    }

    @Test
    void redirect_success_savesPendingOutboxEvent() {
        linkService.redirect(SHORT_CODE, "test-agent");

        var events = outboxEventRepository.findAll();
        assertEquals(1, events.size());
        assertEquals(OutboxStatus.PENDING, events.getFirst().getStatus());
        assertEquals(SHORT_CODE, events.getFirst().getAggregateId());
    }

    @Test
    void redirect_failureAfterOutboxSave_rollsBackOutboxEvent() {
        doThrow(new RuntimeException("crash")).when(linkMetrics).incrementClicks();

        assertThrows(RuntimeException.class, () -> linkService.redirect(SHORT_CODE, "test-agent"));

        assertEquals(0, outboxEventRepository.count());
    }
}