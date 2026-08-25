package com.capsule.returnrefund.dto;

import com.capsule.returnrefund.model.ReturnStage;
import jakarta.validation.constraints.NotNull;

/**
 * DTO for updating the status (stage) of an existing return request.
 * The client just sends the new stage, e.g. { "stage": "RECEIVED" }.
 */
public class UpdateStatusRequest {

    @NotNull(message = "stage is required")
    private ReturnStage stage;

    public ReturnStage getStage() {
        return stage;
    }

    public void setStage(ReturnStage stage) {
        this.stage = stage;
    }
}
