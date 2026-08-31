package com.capsule.analytics.service;

import com.capsule.analytics.client.ReturnServiceClient;
import com.capsule.analytics.dto.AgeingBucketDto;
import com.capsule.analytics.dto.DashboardAnalyticsResponse;
import com.capsule.analytics.dto.KpiMetricDto;
import com.capsule.analytics.dto.OperationsAlertDto;
import com.capsule.analytics.dto.RecoverySliceDto;
import com.capsule.analytics.dto.RefundRateDto;
import com.capsule.analytics.dto.ReturnSummaryDto;
import com.capsule.analytics.dto.StatusSliceDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class AnalyticsComputationService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsComputationService.class);

    private final ReturnServiceClient returnClient;

    public AnalyticsComputationService(ReturnServiceClient returnClient) {
        this.returnClient = returnClient;
    }

    public DashboardAnalyticsResponse computeDashboard() {
        List<ReturnSummaryDto> returns = returnClient.fetchAllReturns();
        log.info("Computing analytics metrics across {} return records", returns.size());

        DashboardAnalyticsResponse response = new DashboardAnalyticsResponse();
        response.setKpis(computeKpis(returns));
        response.setAgeing(computeAgeing(returns));
        response.setRefundStatus(computeStatusSlices(returns));
        response.setRecovery(computeRecovery(returns));
        response.setRefundRate(computeRefundRates(returns));
        response.setAlerts(computeAlerts(returns));

        return response;
    }

    public List<KpiMetricDto> getKpis() {
        return computeKpis(returnClient.fetchAllReturns());
    }

    public List<AgeingBucketDto> getAgeing() {
        return computeAgeing(returnClient.fetchAllReturns());
    }

    public List<RecoverySliceDto> getRecovery() {
        return computeRecovery(returnClient.fetchAllReturns());
    }

    public RefundRateDto getRefundRates() {
        return computeRefundRates(returnClient.fetchAllReturns());
    }

    private List<KpiMetricDto> computeKpis(List<ReturnSummaryDto> rows) {
        int totalReturns = rows.size();
        double totalAmount = rows.stream().mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount()).sum();

        double avgDays = rows.stream()
                .map(ReturnSummaryDto::getRequestedAt)
                .filter(d -> d != null)
                .mapToLong(d -> ChronoUnit.DAYS.between(d, LocalDate.now()))
                .average()
                .orElse(0);

        RefundRateDto rate = computeRefundRates(rows);

        List<KpiMetricDto> list = new ArrayList<>();
        list.add(new KpiMetricDto("total_returns", "Total returns", String.valueOf(totalReturns), "Across all workflow stages", null, null));
        list.add(new KpiMetricDto("avg_processing", "Avg processing time", String.format(Locale.ROOT, "%.1f days", avgDays), "From request date to today", null, null));
        list.add(new KpiMetricDto("recovery_value", "Recovery value", formatInr(totalAmount), "Gross amount currently tracked", null, null));
        list.add(new KpiMetricDto("success_rate", "Refund success rate", rate.getSuccessRatePercentage() + "%", "Approved/Paid vs all decided refunds", null, null));

        return list;
    }

    private List<AgeingBucketDto> computeAgeing(List<ReturnSummaryDto> rows) {
        return List.of(
                createAgeingBucket("0-2 days", rows, 0, 2),
                createAgeingBucket("3-5 days", rows, 3, 5),
                createAgeingBucket("6-10 days", rows, 6, 10),
                createAgeingBucket("11+ days", rows, 11, Integer.MAX_VALUE)
        );
    }

    private AgeingBucketDto createAgeingBucket(String range, List<ReturnSummaryDto> rows, int minDays, int maxDays) {
        LocalDate today = LocalDate.now();
        List<ReturnSummaryDto> matched = rows.stream()
                .filter(r -> {
                    if (r.getRequestedAt() == null) return false;
                    long diff = ChronoUnit.DAYS.between(r.getRequestedAt(), today);
                    return diff >= minDays && diff <= maxDays;
                })
                .toList();

        long count = matched.size();
        double sum = matched.stream().mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount()).sum();
        return new AgeingBucketDto(range, count, sum);
    }

    private List<StatusSliceDto> computeStatusSlices(List<ReturnSummaryDto> rows) {
        long pending = rows.stream().filter(r -> "PENDING".equalsIgnoreCase(r.getRefundStatus())).count();
        long approved = rows.stream().filter(r -> "APPROVED".equalsIgnoreCase(r.getRefundStatus())).count();
        long paid = rows.stream().filter(r -> "PAID".equalsIgnoreCase(r.getRefundStatus()) || "REFUNDED".equalsIgnoreCase(r.getStage())).count();
        long failed = rows.stream().filter(r -> "FAILED".equalsIgnoreCase(r.getRefundStatus()) || "REJECTED".equalsIgnoreCase(r.getRefundStatus())).count();

        return List.of(
                new StatusSliceDto("Pending", pending),
                new StatusSliceDto("Approved", approved),
                new StatusSliceDto("Paid", paid),
                new StatusSliceDto("Failed", failed)
        );
    }

    private List<RecoverySliceDto> computeRecovery(List<ReturnSummaryDto> rows) {
        double resale = rows.stream()
                .filter(r -> "RESALE".equalsIgnoreCase(r.getDisposition()))
                .mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount())
                .sum();

        double refurbish = rows.stream()
                .filter(r -> "REFURBISH".equalsIgnoreCase(r.getDisposition()))
                .mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount())
                .sum();

        double dispose = rows.stream()
                .filter(r -> "DISPOSE".equalsIgnoreCase(r.getDisposition()))
                .mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount())
                .sum();

        return List.of(
                new RecoverySliceDto("Resale", resale),
                new RecoverySliceDto("Refurbish", refurbish),
                new RecoverySliceDto("Dispose", dispose)
        );
    }

    private RefundRateDto computeRefundRates(List<ReturnSummaryDto> rows) {
        long approved = rows.stream().filter(r -> "APPROVED".equalsIgnoreCase(r.getRefundStatus())).count();
        long paid = rows.stream().filter(r -> "PAID".equalsIgnoreCase(r.getRefundStatus()) || "REFUNDED".equalsIgnoreCase(r.getStage())).count();
        long rejected = rows.stream().filter(r -> "FAILED".equalsIgnoreCase(r.getRefundStatus()) || "REJECTED".equalsIgnoreCase(r.getRefundStatus())).count();

        long successful = approved + paid;
        long decided = successful + rejected;
        int rate = decided == 0 ? 0 : (int) Math.round((successful * 100.0) / decided);

        RefundRateDto dto = new RefundRateDto();
        dto.setApprovedCount(approved);
        dto.setPaidCount(paid);
        dto.setRejectedCount(rejected);
        dto.setTotalDecided(decided);
        dto.setSuccessRatePercentage(rate);
        return dto;
    }

    private List<OperationsAlertDto> computeAlerts(List<ReturnSummaryDto> rows) {
        List<OperationsAlertDto> alerts = new ArrayList<>();
        LocalDate today = LocalDate.now();

        long aged = rows.stream()
                .filter(r -> r.getRequestedAt() != null)
                .filter(r -> ChronoUnit.DAYS.between(r.getRequestedAt(), today) >= 11)
                .filter(r -> !"PAID".equalsIgnoreCase(r.getRefundStatus()) && !"REFUNDED".equalsIgnoreCase(r.getStage()))
                .count();

        if (aged > 0) {
            alerts.add(new OperationsAlertDto(
                    "sla-ageing-11",
                    "critical",
                    "SLA breach: ageing returns",
                    aged + " return(s) have been open for 11+ days without refund completion.",
                    "Close or escalate within 11 days"
            ));
        }

        long pendingInspected = rows.stream()
                .filter(r -> "INSPECTED".equalsIgnoreCase(r.getStage()))
                .filter(r -> "PENDING".equalsIgnoreCase(r.getRefundStatus()))
                .count();

        if (pendingInspected > 0) {
            alerts.add(new OperationsAlertDto(
                    "pending-analyst",
                    "warning",
                    "Refunds awaiting analyst decision",
                    pendingInspected + " inspected return(s) are waiting for approve/reject.",
                    "Decision SLA: 2 business days"
            ));
        }

        return alerts;
    }

    private String formatInr(double amount) {
        NumberFormat inr = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN"));
        return inr.format(amount);
    }
}
