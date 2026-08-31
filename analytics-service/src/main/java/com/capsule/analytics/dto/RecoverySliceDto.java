package com.capsule.analytics.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RecoverySliceDto {
    @JsonProperty("disposition")
    private String label;
    private double value;

    public RecoverySliceDto() {}

    public RecoverySliceDto(String label, double value) {
        this.label = label;
        this.value = value;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public double getValue() {
        return value;
    }

    public void setValue(double value) {
        this.value = value;
    }
}
