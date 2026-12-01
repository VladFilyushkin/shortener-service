package com.vladislav.metric;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class LinkMetrics {

    private final Counter createdCounter;
    private final Counter clicksCounter;

    public LinkMetrics(MeterRegistry meterRegistry) {
        createdCounter = Counter.builder("links.creation")
                .description("Number of successfully created short links")
                .register(meterRegistry);
        clicksCounter = Counter.builder("links.clicks")
                .description("Number of successful short-link redirects")
                .register(meterRegistry);
    }

    public void incrementCreated() {
        createdCounter.increment();
    }

    public void incrementClicks() {
        clicksCounter.increment();
    }
}
