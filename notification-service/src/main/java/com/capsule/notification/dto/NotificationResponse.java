package com.capsule.notification.dto;

import com.capsule.notification.model.NotificationChannel;
import com.capsule.notification.model.NotificationRecord;
import com.capsule.notification.model.NotificationStatus;
import com.capsule.notification.model.NotificationType;

import java.time.LocalDateTime;

public class NotificationResponse {

    private String id;
    private String returnRequestId;
    private String recipient;
    private NotificationChannel channel;
    private NotificationType type;
    private String title;
    private String message;
    private NotificationStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime sentAt;
    private boolean read;

    public static NotificationResponse fromEntity(NotificationRecord record) {
        NotificationResponse res = new NotificationResponse();
        res.setId(record.getId());
        res.setReturnRequestId(record.getReturnRequestId());
        res.setRecipient(record.getRecipient());
        res.setChannel(record.getChannel());
        res.setType(record.getType());
        res.setTitle(record.getTitle());
        res.setMessage(record.getMessage());
        res.setStatus(record.getStatus());
        res.setCreatedAt(record.getCreatedAt());
        res.setSentAt(record.getSentAt());
        res.setRead(record.isRead());
        return res;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getReturnRequestId() {
        return returnRequestId;
    }

    public void setReturnRequestId(String returnRequestId) {
        this.returnRequestId = returnRequestId;
    }

    public String getRecipient() {
        return recipient;
    }

    public void setRecipient(String recipient) {
        this.recipient = recipient;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public void setChannel(NotificationChannel channel) {
        this.channel = channel;
    }

    public NotificationType getType() {
        return type;
    }

    public void setType(NotificationType type) {
        this.type = type;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public void setStatus(NotificationStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }
}
