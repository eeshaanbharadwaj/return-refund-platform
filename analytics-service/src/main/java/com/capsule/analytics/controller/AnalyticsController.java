package com.capsule.analytics.controller;

import com.capsule.analytics.dto.AgeingBucketDto;
import com.capsule.analytics.dto.DashboardAnalyticsResponse;
import com.capsule.analytics.dto.KpiMetricDto;
import com.capsule.analytics.dto.RecoverySliceDto;
import com.capsule.analytics.dto.RefundRateDto;
import com.capsule.analytics.service.AnalyticsComputationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/analytics")
@CrossOrigin(origins = "*")
@Tag(name = "Analytics Microservice", description = "Operations and executive business metrics computation engine")
public class AnalyticsController {

    private final AnalyticsComputationService analyticsService;

    public AnalyticsController(AnalyticsComputationService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Get aggregated analytics dashboard payload", description = "Aggregates KPIs, ageing distribution, refund conversion rates, and recovery value")
    public ResponseEntity<DashboardAnalyticsResponse> getDashboard() {
        DashboardAnalyticsResponse response = analyticsService.computeDashboard();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/kpis")
    @Operation(summary = "Get KPI summaries", description = "Total returns, processing duration SLA, recovery value, and success rates")
    public ResponseEntity<List<KpiMetricDto>> getKpis() {
        List<KpiMetricDto> list = analyticsService.getKpis();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/ageing")
    @Operation(summary = "Get SLA ageing distribution", description = "Returns breakdown across 0-2d, 3-5d, 6-10d, and 11+d buckets")
    public ResponseEntity<List<AgeingBucketDto>> getAgeing() {
        List<AgeingBucketDto> list = analyticsService.getAgeing();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/recovery")
    @Operation(summary = "Get disposition financial recovery breakdown", description = "Aggregates value by Resale, Refurbishment, and Disposal")
    public ResponseEntity<List<RecoverySliceDto>> getRecovery() {
        List<RecoverySliceDto> list = analyticsService.getRecovery();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/refund-rates")
    @Operation(summary = "Get refund approval and conversion metrics")
    public ResponseEntity<RefundRateDto> getRefundRates() {
        RefundRateDto rate = analyticsService.getRefundRates();
        return ResponseEntity.ok(rate);
    }
}
