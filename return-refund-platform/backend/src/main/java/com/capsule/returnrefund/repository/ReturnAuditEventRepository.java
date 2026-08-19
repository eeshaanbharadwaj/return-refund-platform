package com.capsule.returnrefund.repository;

import com.capsule.returnrefund.model.ReturnAuditEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Mongo repository for fetching/storing return audit timeline events.
 */
public interface ReturnAuditEventRepository extends MongoRepository<ReturnAuditEvent, String> {

    List<ReturnAuditEvent> findByReturnRequestIdOrderByOccurredAtDesc(String returnRequestId);
}
