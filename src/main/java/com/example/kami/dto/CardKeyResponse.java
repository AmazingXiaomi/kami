package com.example.kami.dto;

import java.time.Instant;

public class CardKeyResponse {

    private String cardKey;
    private String projectId;
    private Instant createdAt;

    public CardKeyResponse() {
    }

    public CardKeyResponse(String cardKey, String projectId, Instant createdAt) {
        this.cardKey = cardKey;
        this.projectId = projectId;
        this.createdAt = createdAt;
    }

    public String getCardKey() {
        return cardKey;
    }

    public void setCardKey(String cardKey) {
        this.cardKey = cardKey;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
