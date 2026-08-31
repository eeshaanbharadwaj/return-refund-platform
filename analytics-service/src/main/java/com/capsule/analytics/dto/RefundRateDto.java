package com.capsule.analytics.dto;

public class RefundRateDto {
    private long totalDecided;
    private long approvedCount;
    private long paidCount;
    private long rejectedCount;
    private int successRatePercentage;

    public long getTotalDecided() {
        return totalDecided;
    }

    public void setTotalDecided(long totalDecided) {
        this.totalDecided = totalDecided;
    }

    public long getApprovedCount() {
        return approvedCount;
    }

    public void setApprovedCount(long approvedCount) {
        this.approvedCount = approvedCount;
    }

    public long getPaidCount() {
        return paidCount;
    }

    public void setPaidCount(long paidCount) {
        this.paidCount = paidCount;
    }

    public long getRejectedCount() {
        return rejectedCount;
    }

    public void setRejectedCount(long rejectedCount) {
        this.rejectedCount = rejectedCount;
    }

    public int getSuccessRatePercentage() {
        return successRatePercentage;
    }

    public void setSuccessRatePercentage(int successRatePercentage) {
        this.successRatePercentage = successRatePercentage;
    }
}
