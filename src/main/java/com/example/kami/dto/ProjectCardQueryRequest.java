package com.example.kami.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ProjectCardQueryRequest {

    @NotBlank(message = "projectId must not be blank")
    @Size(max = 64, message = "projectId must not exceed 64 characters")
    private String projectId;

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }
}
