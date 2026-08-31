package com.capsule.analytics.client;

import com.capsule.analytics.dto.ReturnSummaryDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class ReturnServiceClient {

    private static final Logger log = LoggerFactory.getLogger(ReturnServiceClient.class);

    private final RestClient restClient;
    private final String returnServiceUrl;

    public ReturnServiceClient(RestClient restClient,
                               @Value("${services.return-service.url:http://localhost:8080/api/returns}") String returnServiceUrl) {
        this.restClient = restClient;
        this.returnServiceUrl = returnServiceUrl;
    }

    public List<ReturnSummaryDto> fetchAllReturns() {
        try {
            log.info("Fetching returns from upstream service at {}", returnServiceUrl);
            List<ReturnSummaryDto> result = restClient.get()
                    .uri(returnServiceUrl)
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<ReturnSummaryDto>>() {});

            if (result != null) {
                return result;
            }
        } catch (Exception ex) {
            log.warn("Could not fetch returns from upstream {}: {}. Returning empty dataset.",
                    returnServiceUrl, ex.getMessage());
        }

        return List.of();
    }
}
