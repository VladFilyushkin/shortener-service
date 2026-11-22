package com.vladislav.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient analyticsWebClient(WebClient.Builder builder,
                                        @Value("${analytics.url}") String analyticsUrl) {
        return builder.baseUrl(analyticsUrl).build();
    }
}
