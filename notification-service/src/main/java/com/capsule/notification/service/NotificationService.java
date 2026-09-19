package com.capsule.notification.service;

import com.capsule.notification.dto.NotificationResponse;
import com.capsule.notification.dto.TriggerNotificationRequest;
import com.capsule.notification.exception.NotificationNotFoundException;
import com.capsule.notification.model.NotificationChannel;
import com.capsule.notification.model.NotificationRecord;
import com.capsule.notification.model.NotificationStatus;
import com.capsule.notification.repository.NotificationRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final Optional<NotificationRepository> repository;
    private final TemplateEngineService templateEngine;
    private final MeterRegistry meterRegistry;

    // In-memory fallback if MongoDB is unreachable
    private final Map<String, NotificationRecord> inMemoryStore = new ConcurrentHashMap<>();

    @Autowired
    public NotificationService(Optional<NotificationRepository> repository,
                               TemplateEngineService templateEngine,
                               MeterRegistry meterRegistry) {
        this.repository = repository;
        this.templateEngine = templateEngine;
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public NotificationService(Optional<NotificationRepository> repository,
                               TemplateEngineService templateEngine) {
        this(repository, templateEngine, new SimpleMeterRegistry());
    }

    private void recordMetricSafely(Runnable runnable) {
        try {
            runnable.run();
        } catch (Exception ex) {
            log.warn("Failed to record metric: {}", ex.getMessage());
        }
    }

    public NotificationResponse triggerNotification(TriggerNotificationRequest request) {
        try {
            TemplateEngineService.TemplateResult template = templateEngine.generate(request);

            NotificationRecord record = new NotificationRecord();
            record.setId(UUID.randomUUID().toString());
            record.setReturnRequestId(request.getReturnRequestId());
            record.setRecipient(request.getRecipient());
            record.setChannel(request.getChannel() != null ? request.getChannel() : NotificationChannel.EMAIL);
            record.setType(request.getType());
            record.setTitle(template.getTitle());
            record.setMessage(template.getMessage());
            record.setCreatedAt(LocalDateTime.now());
            record.setSentAt(LocalDateTime.now());
            record.setStatus(NotificationStatus.SENT);
            record.setRead(false);

            // Simulate delivery via chosen channel
            simulateChannelDispatch(record);

            NotificationRecord saved = persist(record);
            log.info("Dispatched notification [{}] to [{}] via [{}] for return [{}]",
                    saved.getId(), saved.getRecipient(), saved.getChannel(), saved.getReturnRequestId());

            recordMetricSafely(() -> meterRegistry.counter("capsule_notifications_sent_total",
                    "channel", record.getChannel().name().toLowerCase(Locale.ROOT),
                    "status", "sent").increment());

            return NotificationResponse.fromEntity(saved);
        } catch (Exception ex) {
            String channel = request != null && request.getChannel() != null
                    ? request.getChannel().name().toLowerCase(Locale.ROOT)
                    : "email";
            recordMetricSafely(() -> meterRegistry.counter("capsule_notifications_sent_total",
                    "channel", channel,
                    "status", "failed").increment());
            throw ex;
        }
    }

    public List<NotificationResponse> getAllNotifications(String recipient, String returnRequestId) {
        List<NotificationRecord> records = fetchAll();

        return records.stream()
                .filter(r -> recipient == null || recipient.isBlank() || recipient.equalsIgnoreCase(r.getRecipient()))
                .filter(r -> returnRequestId == null || returnRequestId.isBlank() || returnRequestId.equalsIgnoreCase(r.getReturnRequestId()))
                .sorted(Comparator.comparing(NotificationRecord::getCreatedAt).reversed())
                .map(NotificationResponse::fromEntity)
                .collect(Collectors.toList());
    }

    public NotificationResponse getById(String id) {
        NotificationRecord record = findById(id)
                .orElseThrow(() -> new NotificationNotFoundException(id));
        return NotificationResponse.fromEntity(record);
    }

    public List<NotificationResponse> getByReturnRequestId(String returnRequestId) {
        return getAllNotifications(null, returnRequestId);
    }

    public List<NotificationResponse> getByRecipient(String recipient) {
        return getAllNotifications(recipient, null);
    }

    public NotificationResponse markAsRead(String id) {
        NotificationRecord record = findById(id)
                .orElseThrow(() -> new NotificationNotFoundException(id));
        record.setRead(true);
        NotificationRecord saved = persist(record);
        return NotificationResponse.fromEntity(saved);
    }

    private void simulateChannelDispatch(NotificationRecord record) {
        log.debug("Simulating dispatch: Channel={}, To={}, Title='{}'",
                record.getChannel(), record.getRecipient(), record.getTitle());
    }

    private NotificationRecord persist(NotificationRecord record) {
        inMemoryStore.put(record.getId(), record);
        if (repository.isPresent()) {
            try {
                return repository.get().save(record);
            } catch (DataAccessException ex) {
                log.warn("MongoDB unavailable in NotificationService, stored in-memory: {}", ex.getMessage());
            }
        }
        return record;
    }

    private List<NotificationRecord> fetchAll() {
        if (repository.isPresent()) {
            try {
                return repository.get().findAll();
            } catch (DataAccessException ex) {
                log.warn("MongoDB unavailable in NotificationService fetchAll, reading in-memory: {}", ex.getMessage());
            }
        }
        return new ArrayList<>(inMemoryStore.values());
    }

    private Optional<NotificationRecord> findById(String id) {
        if (repository.isPresent()) {
            try {
                Optional<NotificationRecord> entity = repository.get().findById(id);
                if (entity.isPresent()) {
                    return entity;
                }
            } catch (DataAccessException ex) {
                log.warn("MongoDB unavailable in NotificationService findById: {}", ex.getMessage());
            }
        }
        return Optional.ofNullable(inMemoryStore.get(id));
    }
}
