package com.capsule.analytics.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AgeingBucketDto {
    @JsonProperty("bucket")
    private String range;
    private long count;
    private double value;

    public AgeingBucketDto() {}

    public AgeingBucketDto(String range, long count, double value) {
        this.range = range;
        this.count = count;
        this.value = value;
    }

    public String getRange() {
        return range;
    }

    public void setRange(String range) {
        this.range = range;
    }

    public long getCount() {
        return count;
    }

    public void setCount(long count) {
        this.count = count;
    }

    public double getValue() {
        return value;
    }

    public void setValue(double value) {
        this.value = value;
    }
}
