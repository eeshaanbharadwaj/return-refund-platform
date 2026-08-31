package com.capsule.analytics;

import com.capsule.analytics.client.ReturnServiceClient;
import com.capsule.analytics.dto.AgeingBucketDto;
import com.capsule.analytics.dto.DashboardAnalyticsResponse;
import com.capsule.analytics.dto.KpiMetricDto;
import com.capsule.analytics.dto.RecoverySliceDto;
import com.capsule.analytics.dto.RefundRateDto;
import com.capsule.analytics.dto.ReturnSummaryDto;
import com.capsule.analytics.service.AnalyticsComputationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsComputationServiceTest {

    @Mock
    private ReturnServiceClient returnClient;

    private AnalyticsComputationService analyticsService;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsComputationService(returnClient);
    }

    @Test
    void computeDashboard_shouldComputeCompleteDashboardResponse() {
        ReturnSummaryDto r1 = new ReturnSummaryDto();
        r1.setId("R1");
        r1.setAmount(1000.0);
        r1.setStage("REFUND_APPROVED");
        r1.setRefundStatus("APPROVED");
        r1.setDisposition("RESALE");
        r1.setRequestedAt(LocalDate.now().minusDays(1));

        ReturnSummaryDto r2 = new ReturnSummaryDto();
        r2.setId("R2");
        r2.setAmount(500.0);
        r2.setStage("INSPECTED");
        r2.setRefundStatus("FAILED");
        r2.setDisposition("DISPOSE");
        r2.setRequestedAt(LocalDate.now().minusDays(4));

        when(returnClient.fetchAllReturns()).thenReturn(List.of(r1, r2));

        DashboardAnalyticsResponse dashboard = analyticsService.computeDashboard();

        assertNotNull(dashboard);

        // KPIs
        List<KpiMetricDto> kpis = dashboard.getKpis();
        assertEquals(4, kpis.size());
        assertEquals("2", kpis.stream().filter(k -> k.getId().equals("total_returns")).findFirst().get().getValue());

        // Ageing
        List<AgeingBucketDto> ageing = dashboard.getAgeing();
        assertEquals(4, ageing.size());
        assertEquals(1, ageing.get(0).getCount()); // 0-2 days has R1
        assertEquals(1, ageing.get(1).getCount()); // 3-5 days has R2

        // Recovery
        List<RecoverySliceDto> recovery = dashboard.getRecovery();
        assertEquals(3, recovery.size());
        assertEquals(1000.0, recovery.stream().filter(s -> s.getLabel().equals("Resale")).findFirst().get().getValue());
        assertEquals(500.0, recovery.stream().filter(s -> s.getLabel().equals("Dispose")).findFirst().get().getValue());

        // Refund rate: 1 approved out of 2 decided = 50%
        RefundRateDto refundRate = dashboard.getRefundRate();
        assertEquals(2, refundRate.getTotalDecided());
        assertEquals(1, refundRate.getApprovedCount());
        assertEquals(1, refundRate.getRejectedCount());
        assertEquals(50, refundRate.getSuccessRatePercentage());
        assertNotNull(dashboard.getAlerts());
        assertEquals(0, dashboard.getAlerts().size());
    }

    @Test
    void computeDashboard_shouldRaiseAlertsFromRealAgeingAndPendingDecisions() {
        ReturnSummaryDto aged = new ReturnSummaryDto();
        aged.setId("AGED");
        aged.setAmount(200.0);
        aged.setStage("REQUESTED");
        aged.setRefundStatus("PENDING");
        aged.setRequestedAt(LocalDate.now().minusDays(12));

        ReturnSummaryDto pendingDecision = new ReturnSummaryDto();
        pendingDecision.setId("PEND");
        pendingDecision.setAmount(100.0);
        pendingDecision.setStage("INSPECTED");
        pendingDecision.setRefundStatus("PENDING");
        pendingDecision.setRequestedAt(LocalDate.now().minusDays(3));

        when(returnClient.fetchAllReturns()).thenReturn(List.of(aged, pendingDecision));

        DashboardAnalyticsResponse dashboard = analyticsService.computeDashboard();
        assertEquals(2, dashboard.getAlerts().size());
    }

    @Test
    void getKpis_shouldNotBeEmpty() {
        when(returnClient.fetchAllReturns()).thenReturn(List.of());
        List<KpiMetricDto> kpis = analyticsService.getKpis();
        assertFalse(kpis.isEmpty());
    }
}
