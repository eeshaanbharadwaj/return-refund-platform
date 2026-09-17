package com.capsule.notification;

import com.capsule.notification.dto.NotificationResponse;
import com.capsule.notification.dto.TriggerNotificationRequest;
import com.capsule.notification.model.NotificationChannel;
import com.capsule.notification.model.NotificationRecord;
import com.capsule.notification.model.NotificationStatus;
import com.capsule.notification.model.NotificationType;
import com.capsule.notification.repository.NotificationRepository;
import com.capsule.notification.service.NotificationService;
import com.capsule.notification.service.TemplateEngineService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    private TemplateEngineService templateEngine;
    private MeterRegistry meterRegistry;
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        templateEngine = new TemplateEngineService();
        meterRegistry = new SimpleMeterRegistry();
        notificationService = new NotificationService(Optional.of(repository), templateEngine, meterRegistry);
    }

    @Test
    void triggerNotification_shouldCreateAndSaveReturnCreatedNotification() {
        TriggerNotificationRequest req = new TriggerNotificationRequest();
        req.setReturnRequestId("RET-101");
        req.setRecipient("customer@example.com");
        req.setType(NotificationType.RETURN_CREATED);
        req.setChannel(NotificationChannel.EMAIL);
        req.setMetadata(Map.of("itemName", "Wireless Earbuds"));

        when(repository.save(any(NotificationRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse response = notificationService.triggerNotification(req);

        assertNotNull(response);
        assertEquals("RET-101", response.getReturnRequestId());
        assertEquals("customer@example.com", response.getRecipient());
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertTrue(response.getTitle().contains("RET-101"));
        assertTrue(response.getMessage().contains("Wireless Earbuds"));
        assertFalse(response.isRead());
        assertEquals(1.0, meterRegistry.get("capsule_notifications_sent_total")
                .tag("channel", "email")
                .tag("status", "sent")
                .counter().count());
    }

    @Test
    void triggerNotification_shouldIncrementFailedCounterWhenRepositoryThrows() {
        TriggerNotificationRequest req = new TriggerNotificationRequest();
        req.setReturnRequestId("RET-ERR");
        req.setRecipient("fail@example.com");
        req.setType(NotificationType.RETURN_CREATED);
        req.setChannel(NotificationChannel.SMS);

        when(repository.save(any(NotificationRecord.class))).thenThrow(new RuntimeException("db error"));

        assertThrows(RuntimeException.class, () -> notificationService.triggerNotification(req));

        assertEquals(1.0, meterRegistry.get("capsule_notifications_sent_total")
                .tag("channel", "sms")
                .tag("status", "failed")
                .counter().count());
    }

    @Test
    void triggerNotification_shouldFormatRefundApprovedNotification() {
        TriggerNotificationRequest req = new TriggerNotificationRequest();
        req.setReturnRequestId("RET-202");
        req.setRecipient("user2@example.com");
        req.setType(NotificationType.REFUND_APPROVED);
        req.setChannel(NotificationChannel.SMS);
        req.setMetadata(Map.of("amount", "1499.00"));

        when(repository.save(any(NotificationRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse response = notificationService.triggerNotification(req);

        assertNotNull(response);
        assertEquals(NotificationChannel.SMS, response.getChannel());
        assertTrue(response.getTitle().contains("Refund Approved"));
        assertTrue(response.getMessage().contains("₹1499.00"));
    }

    @Test
    void getAllNotifications_shouldFilterByRecipient() {
        NotificationRecord r1 = new NotificationRecord();
        r1.setId("n1");
        r1.setRecipient("alice@test.com");
        r1.setReturnRequestId("R1");

        NotificationRecord r2 = new NotificationRecord();
        r2.setId("n2");
        r2.setRecipient("bob@test.com");
        r2.setReturnRequestId("R2");

        when(repository.findAll()).thenReturn(List.of(r1, r2));

        List<NotificationResponse> aliceList = notificationService.getAllNotifications("alice@test.com", null);
        assertEquals(1, aliceList.size());
        assertEquals("alice@test.com", aliceList.get(0).getRecipient());
    }
}
