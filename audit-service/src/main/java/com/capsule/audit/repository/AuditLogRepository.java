package com.capsule.audit.repository;

import com.capsule.audit.model.ActionType;
import com.capsule.audit.model.AuditLogEntry;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends MongoRepository<AuditLogEntry, String> {
    List<AuditLogEntry> findByReturnRequestIdOrderByTimestampDesc(String returnRequestId);
    List<AuditLogEntry> findByActorOrderByTimestampDesc(String actor);
    List<AuditLogEntry> findByActionOrderByTimestampDesc(ActionType action);
}
