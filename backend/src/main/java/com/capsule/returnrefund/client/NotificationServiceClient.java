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
public class NotificationServiceClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceClient.class);

    private final RestClient restClient;
    private final String notificationServiceUrl;

    public NotificationServiceClient(RestClient restClient,
                                     @Value("${services.notification.url:http://localhost:8081/api/notifications}") String notificationServiceUrl) {
        this.restClient = restClient;
        this.notificationServiceUrl = notificationServiceUrl;
    }

    @Async
    public void sendNotification(String returnRequestId,
                                 String recipient,
                                 String eventType,
                                 String channel,
                                 Map<String, Object> metadata) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("returnRequestId", returnRequestId);
            payload.put("recipient", recipient != null && !recipient.isBlank() ? recipient : "customer@example.com");
            payload.put("type", eventType);
            payload.put("channel", channel != null ? channel : "EMAIL");
            payload.put("metadata", metadata != null ? metadata : Map.of());

            String triggerUrl = notificationServiceUrl.endsWith("/trigger")
                    ? notificationServiceUrl
                    : notificationServiceUrl + "/trigger";

            restClient.post()
                    .uri(triggerUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Dispatched notification event [{}] for return [{}] to Notification Service", eventType, returnRequestId);
        } catch (Exception ex) {
            log.warn("Notification Service at {} is offline or returned error: {}. Proceeding safely.",
                    notificationServiceUrl, ex.getMessage());
        }
    }
}
