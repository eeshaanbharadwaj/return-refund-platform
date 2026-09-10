package com.capsule.audit;

import com.capsule.audit.controller.AuditController;
import com.capsule.audit.dto.AuditLogResponse;
import com.capsule.audit.dto.AuditSummaryResponse;
import com.capsule.audit.dto.CreateAuditLogRequest;
import com.capsule.audit.model.ActionType;
import com.capsule.audit.service.AuditLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuditController.class)
class AuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuditLogService auditLogService;

    @Test
    void createAuditLog_shouldReturn201() throws Exception {
        CreateAuditLogRequest req = new CreateAuditLogRequest();
        req.setReturnRequestId("RET-123");
        req.setAction(ActionType.RETURN_CREATED);
        req.setActor("customer");
        req.setDetails("Created return request");

        AuditLogResponse res = new AuditLogResponse();
        res.setId("log-1");
        res.setReturnRequestId("RET-123");
        res.setAction(ActionType.RETURN_CREATED);
        res.setActor("customer");
        res.setTimestamp(LocalDateTime.now());

        when(auditLogService.createAuditLog(any(CreateAuditLogRequest.class))).thenReturn(res);

        mockMvc.perform(post("/api/audit-logs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("log-1"))
                .andExpect(jsonPath("$.returnRequestId").value("RET-123"))
                .andExpect(jsonPath("$.actor").value("customer"));
    }

    @Test
    void createAuditLog_shouldFailValidationWhenRequiredFieldsMissing() throws Exception {
        CreateAuditLogRequest req = new CreateAuditLogRequest();
        // missing returnRequestId, action, actor

        mockMvc.perform(post("/api/audit-logs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.messages.returnRequestId").exists())
                .andExpect(jsonPath("$.messages.action").exists())
                .andExpect(jsonPath("$.messages.actor").exists());
    }

    @Test
    void getAuditLogs_shouldReturnList() throws Exception {
        AuditLogResponse res = new AuditLogResponse();
        res.setId("log-100");
        res.setReturnRequestId("RET-777");

        when(auditLogService.getAuditLogs(null, null, null)).thenReturn(List.of(res));

        mockMvc.perform(get("/api/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("log-100"));
    }

    @Test
    void getSummary_shouldReturnAuditSummary() throws Exception {
        AuditSummaryResponse summary = new AuditSummaryResponse();
        summary.setTotalEvents(10);
        summary.setUniqueReturnsTracked(5);
        summary.setEventsByAction(Map.of("RETURN_CREATED", 5L, "REFUND_DECIDED", 5L));

        when(auditLogService.getAuditSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/audit-logs/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEvents").value(10))
                .andExpect(jsonPath("$.uniqueReturnsTracked").value(5));
    }

    @Test
    void getById_whenUnexpectedExceptionThrown_shouldReturn500WithSanitizedMessage() throws Exception {
        // A raw exception message could contain internal details (e.g. a
        // MongoDB connection string). The GlobalExceptionHandler's generic
        // Exception.class handler must never leak ex.getMessage() to the
        // client; it should always return the same generic, safe message.
        when(auditLogService.getById("log-1"))
                .thenThrow(new RuntimeException("mongodb://internal-host:27017/audit_db connection refused"));

        mockMvc.perform(get("/api/audit-logs/log-1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred. Please try again later."));
    }
}
