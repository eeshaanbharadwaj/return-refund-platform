package com.capsule.feedback.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class ReturnServiceClient {

    private final RestTemplate restTemplate;
    private final String returnServiceUrl;

    public ReturnServiceClient(RestTemplate restTemplate,
                               @Value("${return.service.url:http://localhost:8080}") String returnServiceUrl) {
        this.restTemplate = restTemplate;
        this.returnServiceUrl = returnServiceUrl;
    }

    public Map<String, Object> getReturnRequest(String returnRequestId) {
        try {
            String url = returnServiceUrl + "/api/returns/" + returnRequestId;
            return restTemplate.getForObject(url, Map.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch return request from backend service", e);
        }
    }
}