package com.capsule.feedback.repository;

import com.capsule.feedback.model.CustomerFeedback;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomerFeedbackRepository extends MongoRepository<CustomerFeedback, String> {

    Optional<CustomerFeedback> findByReturnRequestId(String returnRequestId);

    boolean existsByReturnRequestId(String returnRequestId);
}