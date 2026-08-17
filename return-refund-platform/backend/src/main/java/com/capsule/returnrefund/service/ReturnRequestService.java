package com.capsule.returnrefund.service;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.dto.UpdateStatusRequest;
import com.capsule.returnrefund.exception.ReturnNotFoundException;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * Service (business-logic) layer.
 *
 * The controller stays thin and delegates all the real work here: turning a
 * request DTO into an entity, saving it, fetching records and updating status.
 * We use constructor injection so the repository is easy to mock in tests.
 */
@Service
public class ReturnRequestService {

    private final ReturnRequestRepository repository;
    private final ReturnAuditTrailService auditTrailService;

    // Constructor injection: Spring passes in the repository automatically.
    public ReturnRequestService(ReturnRequestRepository repository,
                                ReturnAuditTrailService auditTrailService) {
        this.repository = repository;
        this.auditTrailService = auditTrailService;
    }

    /** Create a new return request. Sets the initial stage and requested date. */
    public ReturnRequest createReturnRequest(CreateReturnRequest input) {
        ReturnRequest returnRequest = new ReturnRequest();
        returnRequest.setOrderId(input.getOrderId());
        returnRequest.setItemId(input.getItemId());
        returnRequest.setItemName(input.getItemName());
        returnRequest.setReason(input.getReason());
        returnRequest.setAmount(input.getAmount());

        // Backend decides these values, not the client.
        returnRequest.setStage(ReturnStage.REQUESTED);
        returnRequest.setRequestedAt(LocalDate.now());

        ReturnRequest saved = repository.save(returnRequest);
        auditTrailService.logCreated(saved);
        return saved;
    }

    /** Return every return request in the database. */
    public List<ReturnRequest> getAllReturnRequests() {
        return repository.findAll();
    }

    /** Find one return request by id, or throw a 404-friendly exception. */
    public ReturnRequest getReturnRequestById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ReturnNotFoundException(id));
    }

    /** Update the stage/status of an existing return request. */
    public ReturnRequest updateStatus(Long id, UpdateStatusRequest input) {
        // Reuse the lookup above so we get the same not-found behaviour.
        ReturnRequest existing = getReturnRequestById(id);
        ReturnStage previousStage = existing.getStage();
        existing.setStage(input.getStage());
        ReturnRequest saved = repository.save(existing);
        auditTrailService.logStatusUpdated(saved, previousStage, input.getStage());
        return saved;
    }

    /** Delete an existing return request by its identifier. */
    public void deleteReturnRequest(Long id) {
        ReturnRequest existing = getReturnRequestById(id);
        auditTrailService.logDeleted(existing);
        repository.delete(existing);
    }

    /** Get the audit timeline events for one return request. */
    public List<com.capsule.returnrefund.model.ReturnAuditEvent> getAuditEvents(Long id) {
        // Keep 404 behavior consistent if the return itself does not exist.
        getReturnRequestById(id);
        return auditTrailService.getEvents(id);
    }
}
