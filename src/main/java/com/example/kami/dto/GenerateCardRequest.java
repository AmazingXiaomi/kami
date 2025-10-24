package com.example.kami.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class GenerateCardRequest {

    @NotBlank(message = "projectId must not be blank")
    private String projectId;

    @Min(value = 8, message = "Card length must be at least 8 characters")
    @Max(value = 64, message = "Card length must not exceed 64 characters")
    private int length = 16;

    @Pattern(regexp = "^[A-Za-z0-9_-]{0,16}$", message = "prefix must contain only letters, numbers, '-' or '_' and be at most 16 characters")
    private String prefix = "";

    @Pattern(regexp = "^[A-Za-z0-9_-]{0,16}$", message = "suffix must contain only letters, numbers, '-' or '_' and be at most 16 characters")
    private String suffix = "";

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public int getLength() {
        return length;
    }

    public void setLength(int length) {
        this.length = length;
    }

    public String getPrefix() {
        return prefix;
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix == null ? "" : prefix;
    }

    public String getSuffix() {
        return suffix;
    }

    public void setSuffix(String suffix) {
        this.suffix = suffix == null ? "" : suffix;
    }
}
