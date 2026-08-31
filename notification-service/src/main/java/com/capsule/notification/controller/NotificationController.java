package com.capsule.notification.controller;

import com.capsule.notification.dto.NotificationResponse;
import com.capsule.notification.dto.TriggerNotificationRequest;
import com.capsule.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@CrossOrigin(origins = "*")
@Tag(name = "Notification Microservice", description = "Endpoints for triggering and retrieving lifecycle notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping("/trigger")
    @Operation(summary = "Trigger a notification event", description = "Processes an incoming business event, templates message, and records notification")
    public ResponseEntity<NotificationResponse> trigger(@Valid @RequestBody TriggerNotificationRequest request) {
        NotificationResponse response = notificationService.triggerNotification(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Get all notifications", description = "Retrieve notifications with optional filtering by recipient or returnRequestId")
    public ResponseEntity<List<NotificationResponse>> getAll(
            @RequestParam(required = false) String recipient,
            @RequestParam(required = false) String returnRequestId) {
        List<NotificationResponse> list = notificationService.getAllNotifications(recipient, returnRequestId);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get notification by ID")
    public ResponseEntity<NotificationResponse> getById(@PathVariable String id) {
        NotificationResponse response = notificationService.getById(id);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/return/{returnRequestId}")
    @Operation(summary = "Get notifications for a return request")
    public ResponseEntity<List<NotificationResponse>> getByReturnRequestId(@PathVariable String returnRequestId) {
        List<NotificationResponse> list = notificationService.getByReturnRequestId(returnRequestId);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/recipient/{recipient}")
    @Operation(summary = "Get notifications for a specific recipient")
    public ResponseEntity<List<NotificationResponse>> getByRecipient(@PathVariable String recipient) {
        List<NotificationResponse> list = notificationService.getByRecipient(recipient);
        return ResponseEntity.ok(list);
    }

    @PutMapping("/{id}/read")
    @Operation(summary = "Mark a notification as read")
    public ResponseEntity<NotificationResponse> markAsRead(@PathVariable String id) {
        NotificationResponse response = notificationService.markAsRead(id);
        return ResponseEntity.ok(response);
    }
}
