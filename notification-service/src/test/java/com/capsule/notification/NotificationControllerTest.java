package com.capsule.notification;

import com.capsule.notification.controller.NotificationController;
import com.capsule.notification.dto.NotificationResponse;
import com.capsule.notification.dto.TriggerNotificationRequest;
import com.capsule.notification.model.NotificationChannel;
import com.capsule.notification.model.NotificationStatus;
import com.capsule.notification.model.NotificationType;
import com.capsule.notification.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private NotificationService notificationService;

    @Test
    void triggerNotification_shouldReturn201Created() throws Exception {
        TriggerNotificationRequest req = new TriggerNotificationRequest();
        req.setReturnRequestId("RET-555");
        req.setRecipient("customer@example.com");
        req.setType(NotificationType.RETURN_CREATED);
        req.setChannel(NotificationChannel.EMAIL);

        NotificationResponse res = new NotificationResponse();
        res.setId("notif-123");
        res.setReturnRequestId("RET-555");
        res.setRecipient("customer@example.com");
        res.setType(NotificationType.RETURN_CREATED);
        res.setChannel(NotificationChannel.EMAIL);
        res.setTitle("Return Request Received: #RET-555");
        res.setMessage("Your return has been initiated.");
        res.setStatus(NotificationStatus.SENT);
        res.setCreatedAt(LocalDateTime.now());

        when(notificationService.triggerNotification(any(TriggerNotificationRequest.class))).thenReturn(res);

        mockMvc.perform(post("/api/notifications/trigger")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("notif-123"))
                .andExpect(jsonPath("$.returnRequestId").value("RET-555"))
                .andExpect(jsonPath("$.recipient").value("customer@example.com"))
                .andExpect(jsonPath("$.status").value("SENT"));
    }

    @Test
    void triggerNotification_shouldFailValidationWhenFieldsMissing() throws Exception {
        TriggerNotificationRequest req = new TriggerNotificationRequest();
        // missing returnRequestId, recipient, type

        mockMvc.perform(post("/api/notifications/trigger")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.messages.returnRequestId").exists())
                .andExpect(jsonPath("$.messages.recipient").exists());
    }

    @Test
    void getAllNotifications_shouldReturnList() throws Exception {
        NotificationResponse res = new NotificationResponse();
        res.setId("notif-1");
        res.setReturnRequestId("RET-1");

        when(notificationService.getAllNotifications(null, null)).thenReturn(List.of(res));

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("notif-1"));
    }

    @Test
    void markAsRead_shouldUpdateStatus() throws Exception {
        NotificationResponse res = new NotificationResponse();
        res.setId("notif-1");
        res.setRead(true);

        when(notificationService.markAsRead("notif-1")).thenReturn(res);

        mockMvc.perform(put("/api/notifications/{id}/read", "notif-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
    }
}
