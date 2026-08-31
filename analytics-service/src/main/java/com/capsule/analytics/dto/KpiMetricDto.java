package com.capsule.analytics.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class KpiMetricDto {
    private String id;
    private String label;
    private String value;
    @JsonProperty("caption")
    private String helper;
    private String delta;
    @JsonProperty("trend")
    private String deltaType;

    public KpiMetricDto() {}

    public KpiMetricDto(String id, String label, String value, String helper, String delta, String deltaType) {
        this.id = id;
        this.label = label;
        this.value = value;
        this.helper = helper;
        this.delta = delta;
        this.deltaType = deltaType;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getHelper() {
        return helper;
    }

    public void setHelper(String helper) {
        this.helper = helper;
    }

    public String getDelta() {
        return delta;
    }

    public void setDelta(String delta) {
        this.delta = delta;
    }

    public String getDeltaType() {
        return deltaType;
    }

    public void setDeltaType(String deltaType) {
        this.deltaType = deltaType;
    }
}
