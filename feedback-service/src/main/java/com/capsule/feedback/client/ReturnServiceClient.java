package com.capsule.feedback.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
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

    /**
     * Fetches the return request from the backend return-service.
     *
     * NOTE (known, intentionally-preserved behavior): this method currently
     * collapses every failure mode (connection refused, timeout, a genuine
     * 404 "return not found", 5xx) into the same wrapped RuntimeException,
     * which the caller (CustomerFeedbackService) in turn reports as a 503
     * ReturnServiceUnavailableException. Distinguishing a true 404 from a
     * transport failure would change the external HTTP status returned to
     * feedback-service API consumers for that edge case, so it is treated as
     * a functional/business-logic change and is NOT altered here - see
     * docs/ExceptionHandling.md for the documented risk and recommendation.
     */
    public Map<String, Object> getReturnRequest(String returnRequestId) {
        try {
            String url = returnServiceUrl + "/api/returns/" + returnRequestId;
                return restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    }
                ).getBody();
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch return request from backend service", e);
        }
    }
}