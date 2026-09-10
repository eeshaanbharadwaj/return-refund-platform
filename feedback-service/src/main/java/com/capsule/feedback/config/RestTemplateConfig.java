package com.capsule.feedback.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Configuration
public class RestTemplateConfig {

    /**
     * Connect/read timeouts for the synchronous call to the backend
     * return-service (see {@code ReturnServiceClient}). Without an explicit
     * timeout, the default RestTemplate has no bound and a hanging/slow
     * return-service would block feedback-service request threads
     * indefinitely. Values mirror the timeout policy already used by the
     * `backend` service's own microservice RestClient
     * (MicroserviceIntegrationConfig: 1500ms connect / 2500ms read) so both
     * sides of this integration fail at a consistent, bounded time.
     */
    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
                .setConnectTimeout(Duration.ofMillis(1500))
                .setReadTimeout(Duration.ofMillis(2500))
                .build();
    }
}