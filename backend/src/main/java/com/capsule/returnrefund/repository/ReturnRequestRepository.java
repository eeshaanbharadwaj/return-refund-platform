package com.capsule.returnrefund.repository;

import com.capsule.returnrefund.model.ReturnRequest;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

/**
 * MongoDB repository for return request documents.
 */
@Repository
public interface ReturnRequestRepository extends MongoRepository<ReturnRequest, String> {

    long countByOrderIdAndRequestedAtAfter(String orderId, LocalDate requestedAfter);
}
