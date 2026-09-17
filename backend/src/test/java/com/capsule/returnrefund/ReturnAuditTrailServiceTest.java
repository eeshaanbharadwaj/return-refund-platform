package com.capsule.returnrefund;

import com.capsule.returnrefund.client.AuditServiceClient;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.service.ReturnAuditTrailService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

class ReturnAuditTrailServiceTest {

    @Test
    void logCreated_shouldNotPropagateUnexpectedAuditDispatchFailure() {
        AuditServiceClient auditServiceClient = mock(AuditServiceClient.class);
        doThrow(new RuntimeException("audit service unavailable"))
                .when(auditServiceClient)
                .recordAudit(anyString(), anyString(), anyString(), isNull(), anyString(), anyString(), anyMap());

        ReturnAuditTrailService service = new ReturnAuditTrailService(
                Optional.empty(), Optional.of(auditServiceClient));
        ReturnRequest request = new ReturnRequest();
        request.setId("return-1");
        request.setStage(ReturnStage.REQUESTED);

        assertDoesNotThrow(() -> service.logCreated(request));
    }
}
