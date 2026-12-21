package com.vladislav.scheduler;

import com.vladislav.entity.OutboxEvent;
import com.vladislav.entity.OutboxStatus;
import com.vladislav.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.vladislav.config.KafkaTopicConfig.LINK_CLICK_TOPIC;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelay {

    private final OutboxEventRepository outBoxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Scheduled(fixedDelay = 5000)
    public void processOutbox() {

        List<OutboxEvent> events = outBoxEventRepository
                .findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);

        for (OutboxEvent event : events) {
            try {
                kafkaTemplate.send(LINK_CLICK_TOPIC, event.getAggregateId(),
                        event.getPayload())
                        .get(10, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("Outbox event {} was not sent, will retry", event.getId(), e);
                return;
            }

            event.setStatus(OutboxStatus.SENT);
            event.setSentAt(Instant.now());
            outBoxEventRepository.save(event);
        }
    }
}
