package com.capsule.analytics.dto;

import java.util.List;

public class DashboardAnalyticsResponse {

    private List<KpiMetricDto> kpis;
    private List<AgeingBucketDto> ageing;
    private List<StatusSliceDto> refundStatus;
    private List<RecoverySliceDto> recovery;
    private RefundRateDto refundRate;
    private List<OperationsAlertDto> alerts;

    public List<KpiMetricDto> getKpis() {
        return kpis;
    }

    public void setKpis(List<KpiMetricDto> kpis) {
        this.kpis = kpis;
    }

    public List<AgeingBucketDto> getAgeing() {
        return ageing;
    }

    public void setAgeing(List<AgeingBucketDto> ageing) {
        this.ageing = ageing;
    }

    public List<StatusSliceDto> getRefundStatus() {
        return refundStatus;
    }

    public void setRefundStatus(List<StatusSliceDto> refundStatus) {
        this.refundStatus = refundStatus;
    }

    public List<RecoverySliceDto> getRecovery() {
        return recovery;
    }

    public void setRecovery(List<RecoverySliceDto> recovery) {
        this.recovery = recovery;
    }

    public RefundRateDto getRefundRate() {
        return refundRate;
    }

    public void setRefundRate(RefundRateDto refundRate) {
        this.refundRate = refundRate;
    }

    public List<OperationsAlertDto> getAlerts() {
        return alerts;
    }

    public void setAlerts(List<OperationsAlertDto> alerts) {
        this.alerts = alerts;
    }
}
