package com.capsule.analytics;

import com.capsule.analytics.controller.AnalyticsController;
import com.capsule.analytics.dto.AgeingBucketDto;
import com.capsule.analytics.dto.DashboardAnalyticsResponse;
import com.capsule.analytics.dto.KpiMetricDto;
import com.capsule.analytics.dto.RecoverySliceDto;
import com.capsule.analytics.dto.RefundRateDto;
import com.capsule.analytics.dto.StatusSliceDto;
import com.capsule.analytics.service.AnalyticsComputationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AnalyticsController.class)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AnalyticsComputationService analyticsService;

    @Test
    void getDashboard_shouldReturn200WithPayload() throws Exception {
        DashboardAnalyticsResponse res = new DashboardAnalyticsResponse();
        res.setKpis(List.of(new KpiMetricDto("total_returns", "Total returns", "10", "Across all stages", "+5%", "positive")));
        res.setAgeing(List.of(new AgeingBucketDto("0-2 days", 5, 2500.0)));
        res.setRefundStatus(List.of(new StatusSliceDto("Pending", 3)));
        res.setRecovery(List.of(new RecoverySliceDto("Resale", 1500.0)));

        RefundRateDto rate = new RefundRateDto();
        rate.setSuccessRatePercentage(80);
        res.setRefundRate(rate);

        when(analyticsService.computeDashboard()).thenReturn(res);

        mockMvc.perform(get("/api/analytics/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis[0].id").value("total_returns"))
                .andExpect(jsonPath("$.ageing[0].bucket").value("0-2 days"))
                .andExpect(jsonPath("$.refundRate.successRatePercentage").value(80));
    }

    @Test
    void getKpis_shouldReturnList() throws Exception {
        when(analyticsService.getKpis()).thenReturn(List.of(new KpiMetricDto("total_returns", "Total returns", "5", "", "", "")));

        mockMvc.perform(get("/api/analytics/kpis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("total_returns"));
    }

    @Test
    void getAgeing_shouldReturnAgeingBuckets() throws Exception {
        when(analyticsService.getAgeing()).thenReturn(List.of(new AgeingBucketDto("0-2 days", 2, 100.0)));

        mockMvc.perform(get("/api/analytics/ageing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bucket").value("0-2 days"));
    }
}
