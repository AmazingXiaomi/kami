package com.example.kami.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class BatchGenerateCardRequest {

    @Valid
    @NotNull(message = "generation parameters are required")
    private GenerateCardRequest parameters;

    @Min(value = 1, message = "You must request at least one card")
    @Max(value = 500, message = "You cannot request more than 500 cards at once")
    private int count = 10;

    public GenerateCardRequest getParameters() {
        return parameters;
    }

    public void setParameters(GenerateCardRequest parameters) {
        this.parameters = parameters;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }
}
