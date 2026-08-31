package com.capsule.notification.service;

import com.capsule.notification.dto.TriggerNotificationRequest;
import com.capsule.notification.model.NotificationType;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class TemplateEngineService {

    public static class TemplateResult {
        private final String title;
        private final String message;

        public TemplateResult(String title, String message) {
            this.title = title;
            this.message = message;
        }

        public String getTitle() {
            return title;
        }

        public String getMessage() {
            return message;
        }
    }

    public TemplateResult generate(TriggerNotificationRequest request) {
        if (request.getCustomTitle() != null && request.getCustomMessage() != null) {
            return new TemplateResult(request.getCustomTitle(), request.getCustomMessage());
        }

        NotificationType type = request.getType();
        String returnId = request.getReturnRequestId();
        Map<String, Object> meta = request.getMetadata();

        String itemName = meta != null && meta.containsKey("itemName") ? String.valueOf(meta.get("itemName")) : "Item";
        String amount = meta != null && meta.containsKey("amount") ? "₹" + meta.get("amount") : "";
        String stage = meta != null && meta.containsKey("stage") ? String.valueOf(meta.get("stage")) : "";
        String condition = meta != null && meta.containsKey("condition") ? String.valueOf(meta.get("condition")) : "";
        String disposition = meta != null && meta.containsKey("disposition") ? String.valueOf(meta.get("disposition")) : "";

        return switch (type) {
            case RETURN_CREATED -> new TemplateResult(
                    "Return Request Received: #" + returnId,
                    "Your return request for " + itemName + " has been initiated. Our warehouse is preparing for receipt."
            );
            case RETURN_INSPECTED -> new TemplateResult(
                    "Return Inspected: #" + returnId,
                    "Warehouse inspection completed for " + itemName + ". Condition: " + condition + ", Disposition: " + disposition + "."
            );
            case REFUND_APPROVED -> new TemplateResult(
                    "Refund Approved: #" + returnId,
                    "Great news! Your refund of " + amount + " for return #" + returnId + " has been approved and is being disbursed."
            );
            case REFUND_REJECTED -> new TemplateResult(
                    "Refund Update: #" + returnId,
                    "Your refund request for return #" + returnId + " was declined based on warehouse inspection findings."
            );
            case STATUS_UPDATED -> new TemplateResult(
                    "Return Status Updated: #" + returnId,
                    "Return request #" + returnId + " has transitioned to stage: " + stage + "."
            );
            case GENERAL_ALERT -> new TemplateResult(
                    request.getCustomTitle() != null ? request.getCustomTitle() : "Alert on Return #" + returnId,
                    request.getCustomMessage() != null ? request.getCustomMessage() : "System notification for return request #" + returnId
            );
        };
    }
}
