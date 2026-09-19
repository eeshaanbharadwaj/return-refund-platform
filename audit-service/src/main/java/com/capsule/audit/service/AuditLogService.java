package com.capsule.audit.service;

import com.capsule.audit.dto.AuditLogResponse;
import com.capsule.audit.dto.AuditSummaryResponse;
import com.capsule.audit.dto.CreateAuditLogRequest;
import com.capsule.audit.exception.ResourceNotFoundException;
import com.capsule.audit.model.ActionType;
import com.capsule.audit.model.AuditLogEntry;
import com.capsule.audit.repository.AuditLogRepository;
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
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    private final Optional<AuditLogRepository> repository;
    private final MeterRegistry meterRegistry;
    private final Map<String, AuditLogEntry> inMemoryStore = new ConcurrentHashMap<>();

    @Autowired
    public AuditLogService(Optional<AuditLogRepository> repository,
                           MeterRegistry meterRegistry) {
        this.repository = repository;
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public AuditLogService(Optional<AuditLogRepository> repository) {
        this(repository, new SimpleMeterRegistry());
    }

    private void recordMetricSafely(Runnable runnable) {
        try {
            runnable.run();
        } catch (Exception ex) {
            log.warn("Failed to record metric: {}", ex.getMessage());
        }
    }

    public AuditLogResponse createAuditLog(CreateAuditLogRequest request) {
        AuditLogEntry entry = new AuditLogEntry();
        entry.setId(UUID.randomUUID().toString());
        entry.setReturnRequestId(request.getReturnRequestId());
        entry.setAction(request.getAction());
        entry.setActor(request.getActor());
        entry.setPreviousState(request.getPreviousState());
        entry.setNewState(request.getNewState());
        entry.setDetails(request.getDetails());
        entry.setMetadata(request.getMetadata());
        entry.setTimestamp(LocalDateTime.now());

        AuditLogEntry saved = persist(entry);
        log.info("Recorded audit log [{}] action=[{}] actor=[{}] returnId=[{}]",
                saved.getId(), saved.getAction(), saved.getActor(), saved.getReturnRequestId());

        String eventType = saved.getAction() != null ? saved.getAction().name().toLowerCase(Locale.ROOT) : "unknown";
        recordMetricSafely(() -> meterRegistry.counter("capsule_audit_events_written_total",
                "event_type", eventType).increment());

        return AuditLogResponse.fromEntity(saved);
    }

    public List<AuditLogResponse> getAuditLogs(String returnRequestId, String actor, ActionType action) {
        List<AuditLogEntry> entries = fetchAll();

        return entries.stream()
                .filter(e -> returnRequestId == null || returnRequestId.isBlank() || returnRequestId.equalsIgnoreCase(e.getReturnRequestId()))
                .filter(e -> actor == null || actor.isBlank() || actor.equalsIgnoreCase(e.getActor()))
                .filter(e -> action == null || action.equals(e.getAction()))
                .sorted(Comparator.comparing(AuditLogEntry::getTimestamp).reversed())
                .map(AuditLogResponse::fromEntity)
                .collect(Collectors.toList());
    }

    public List<AuditLogResponse> getAuditLogsByReturn(String returnRequestId) {
        return getAuditLogs(returnRequestId, null, null);
    }

    public AuditLogResponse getById(String id) {
        AuditLogEntry entry = findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Audit log not found with ID: " + id));
        return AuditLogResponse.fromEntity(entry);
    }

    public AuditSummaryResponse getAuditSummary() {
        List<AuditLogEntry> all = fetchAll();

        Map<String, Long> byAction = all.stream()
                .collect(Collectors.groupingBy(e -> e.getAction() != null ? e.getAction().name() : "UNKNOWN", Collectors.counting()));

        Map<String, Long> byActor = all.stream()
                .collect(Collectors.groupingBy(e -> e.getActor() != null ? e.getActor() : "UNKNOWN", Collectors.counting()));

        long uniqueReturns = all.stream()
                .map(AuditLogEntry::getReturnRequestId)
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .count();

        AuditSummaryResponse summary = new AuditSummaryResponse();
        summary.setTotalEvents(all.size());
        summary.setEventsByAction(byAction);
        summary.setEventsByActor(byActor);
        summary.setUniqueReturnsTracked(uniqueReturns);

        return summary;
    }

    private AuditLogEntry persist(AuditLogEntry entry) {
        inMemoryStore.put(entry.getId(), entry);
        if (repository.isPresent()) {
            try {
                return repository.get().save(entry);
            } catch (DataAccessException ex) {
                log.warn("MongoDB unavailable in AuditService, stored in-memory: {}", ex.getMessage());
            }
        }
        return entry;
    }

    private List<AuditLogEntry> fetchAll() {
        if (repository.isPresent()) {
            try {
                return repository.get().findAll();
            } catch (DataAccessException ex) {
                log.warn("MongoDB unavailable in AuditService fetchAll, reading in-memory: {}", ex.getMessage());
            }
        }
        return new ArrayList<>(inMemoryStore.values());
    }

    private Optional<AuditLogEntry> findById(String id) {
        if (repository.isPresent()) {
            try {
                Optional<AuditLogEntry> entity = repository.get().findById(id);
                if (entity.isPresent()) {
                    return entity;
                }
            } catch (DataAccessException ex) {
                log.warn("MongoDB unavailable in AuditService findById: {}", ex.getMessage());
            }
        }
        return Optional.ofNullable(inMemoryStore.get(id));
    }
}
