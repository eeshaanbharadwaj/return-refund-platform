package com.capsule.returnrefund.dto;

import com.capsule.returnrefund.model.Disposition;
import com.capsule.returnrefund.model.InspectionCondition;
import jakarta.validation.constraints.NotNull;

/** Request body for recording an inspection result. */
public class RecordInspectionRequest {

    @NotNull(message = "condition is required")
    private InspectionCondition condition;

    @NotNull(message = "disposition is required")
    private Disposition disposition;

    public InspectionCondition getCondition() {
        return condition;
    }

    public void setCondition(InspectionCondition condition) {
        this.condition = condition;
    }

    public Disposition getDisposition() {
        return disposition;
    }

    public void setDisposition(Disposition disposition) {
        this.disposition = disposition;
    }
}
