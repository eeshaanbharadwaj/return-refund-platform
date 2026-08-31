package com.capsule.analytics.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class StatusSliceDto {
    @JsonProperty("status")
    private String label;
    private long count;

    public StatusSliceDto() {}

    public StatusSliceDto(String label, long count) {
        this.label = label;
        this.count = count;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public long getCount() {
        return count;
    }

    public void setCount(long count) {
        this.count = count;
    }
}
