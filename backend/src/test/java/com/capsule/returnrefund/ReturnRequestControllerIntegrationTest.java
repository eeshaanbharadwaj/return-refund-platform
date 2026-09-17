package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ReturnRequestControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldCreateReturnRequest() throws Exception {
        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("ORD-1005");
        request.setItemId("ITEM-5");
        request.setItemName("Bluetooth Speaker");
        request.setReason("defective");
        request.setAmount(45.50);

        mockMvc.perform(post("/api/returns")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value("ORD-1005"))
                .andExpect(jsonPath("$.stage").value("REQUESTED"))
                .andExpect(jsonPath("$.id").exists());
    }

    @Test
    void shouldReturnAllRequests() throws Exception {
        mockMvc.perform(get("/api/returns"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists());
    }

    @Test
    void shouldGetReturnById() throws Exception {
        String id = createReturnAndReturnId();

        mockMvc.perform(get("/api/returns/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void shouldUpdateReturnStatus() throws Exception {
        String id = createReturnAndReturnId();
        String payload = "{\"stage\":\"RECEIVED\"}";

        mockMvc.perform(put("/api/returns/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("RECEIVED"));
    }

    @Test
    void shouldDeleteReturnRequest() throws Exception {
        String id = createReturnAndReturnId();

        mockMvc.perform(delete("/api/returns/{id}", id))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldReturnInspectionQueue() throws Exception {
        mockMvc.perform(get("/api/returns/inspection-queue"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").exists());
    }

    @Test
    void shouldRecordInspection() throws Exception {
        String id = createReturnAndReturnId();
        mockMvc.perform(put("/api/returns/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stage\":\"RECEIVED\"}"))
            .andExpect(status().isOk());

        String payload = "{" +
            "\"condition\":\"GOOD\"," +
            "\"disposition\":\"RESALE\"" +
            "}";

        mockMvc.perform(put("/api/returns/{id}/inspection", id)
            .contentType(MediaType.APPLICATION_JSON)
            .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stage").value("INSPECTED"));
    }

    @Test
    void shouldReturnAnalystDashboard() throws Exception {
        mockMvc.perform(get("/api/returns/analyst/dashboard"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pending").isArray())
            .andExpect(jsonPath("$.reconciliation").isArray());
    }

    @Test
    void shouldApplyAnalystDecision() throws Exception {
        String id = createReturnAndReturnId();
        String inspectPayload = "{" +
            "\"condition\":\"GOOD\"," +
            "\"disposition\":\"RESALE\"" +
            "}";

        mockMvc.perform(put("/api/returns/{id}/inspection", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(inspectPayload))
            .andExpect(status().isOk());

        String decisionPayload = "{" +
            "\"decision\":\"APPROVE\"" +
            "}";

        mockMvc.perform(put("/api/returns/{id}/decision", id)
            .contentType(MediaType.APPLICATION_JSON)
            .content(decisionPayload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stage").value("REFUND_APPROVED"));
    }

    @Test
    void shouldReturnOperationsAnalytics() throws Exception {
        mockMvc.perform(get("/api/returns/operations/analytics"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.kpis").isArray())
            .andExpect(jsonPath("$.ageing").isArray())
            .andExpect(jsonPath("$.refundStatus").isArray())
            .andExpect(jsonPath("$.recovery").isArray());
    }

    @Test
    void shouldRejectInvalidCreateRequest() throws Exception {
        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("");
        request.setItemId("");
        request.setItemName("");
        request.setReason("");
        request.setAmount(-10.0);

        mockMvc.perform(post("/api/returns")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages").isMap())
                .andExpect(jsonPath("$.messages").value(hasKey("orderId")));
    }

    private String createReturnAndReturnId() throws Exception {
        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("ORD-MONGO-" + System.currentTimeMillis());
        request.setItemId("ITEM-MONGO-" + System.currentTimeMillis());
        request.setItemName("Mongo Compatible Item");
        request.setReason("defective");
        request.setAmount(19.99);

        MvcResult result = mockMvc.perform(post("/api/returns")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.get("id").asText();
    }
}
