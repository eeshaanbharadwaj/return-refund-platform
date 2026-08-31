package com.capsule.returnrefund.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class AnalyticsServiceClient {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsServiceClient.class);

    private final RestClient restClient;
    private final String analyticsServiceUrl;

    public AnalyticsServiceClient(RestClient restClient,
                                  @Value("${services.analytics.url:http://localhost:8083/api/analytics}") String analyticsServiceUrl) {
        this.restClient = restClient;
        this.analyticsServiceUrl = analyticsServiceUrl;
    }

    public Map<String, Object> fetchDashboard() {
        String dashboardUrl = analyticsServiceUrl.endsWith("/dashboard")
                ? analyticsServiceUrl
                : analyticsServiceUrl + "/dashboard";

        log.info("Fetching operations analytics from {}", dashboardUrl);
        Map<String, Object> body = restClient.get()
                .uri(dashboardUrl)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});

        if (body == null) {
            throw new IllegalStateException("Analytics service returned an empty dashboard payload");
        }
        return body;
    }
}
