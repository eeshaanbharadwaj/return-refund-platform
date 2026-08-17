package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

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
                .andExpect(jsonPath("$.stage").value("REQUESTED"));
    }

    @Test
    void shouldReturnAllRequests() throws Exception {
        mockMvc.perform(get("/api/returns"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists());
    }

    @Test
    void shouldGetReturnById() throws Exception {
        mockMvc.perform(get("/api/returns/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void shouldUpdateReturnStatus() throws Exception {
        String payload = "{\"stage\":\"RECEIVED\"}";

        mockMvc.perform(put("/api/returns/1/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("RECEIVED"));
    }

    @Test
    void shouldDeleteReturnRequest() throws Exception {
        mockMvc.perform(delete("/api/returns/1"))
                .andExpect(status().isNoContent());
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
}
