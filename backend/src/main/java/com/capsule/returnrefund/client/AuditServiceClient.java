package com.capsule.returnrefund.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;

@Component
public class AuditServiceClient {

    private static final Logger log = LoggerFactory.getLogger(AuditServiceClient.class);

    private final RestClient restClient;
    private final String auditServiceUrl;

    public AuditServiceClient(RestClient restClient,
                              @Value("${services.audit.url:http://localhost:8082/api/audit-logs}") String auditServiceUrl) {
        this.restClient = restClient;
        this.auditServiceUrl = auditServiceUrl;
    }

    @Async
    public void recordAudit(String returnRequestId,
                            String action,
                            String actor,
                            String previousState,
                            String newState,
                            String details,
                            Map<String, Object> metadata) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("returnRequestId", returnRequestId);
            payload.put("action", action);
            payload.put("actor", actor != null ? actor : "system");
            payload.put("previousState", previousState);
            payload.put("newState", newState);
            payload.put("details", details);
            payload.put("metadata", metadata != null ? metadata : Map.of());

            restClient.post()
                    .uri(auditServiceUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Dispatched audit action [{}] for return [{}] to Audit Service", action, returnRequestId);
        } catch (Exception ex) {
            log.warn("Audit Service at {} is offline or returned error: {}. Proceeding safely.",
                    auditServiceUrl, ex.getMessage());
        }
    }
}
